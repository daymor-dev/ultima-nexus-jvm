/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.file.s3;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventorySource;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;

/**
 * {@link FileStoragePort} backed by any S3-compatible object store.
 *
 * <p>
 * Fulfils the vendor-neutral file-storage contract through the AWS SDK v2
 * {@link S3Client}. Because the client is created with an endpoint override and
 * path-style access, the same backend speaks to AWS S3, Google Cloud Storage,
 * Oracle Cloud, MinIO, or Backblaze B2 — the provider is a matter of
 * configuration, not code. The framework's logical bucket maps to an S3 bucket
 * and is created on first write if missing, so a fresh store needs no manual
 * provisioning. Uploads stream to the store: when the caller supplies the
 * content length the stream is sent directly, and when the length is unknown
 * the content is spooled to a temporary file so a large object is never
 * buffered on the heap. Downloads stream straight off the store's response.
 * Any {@link S3Exception} or {@link IOException} is translated into a
 * {@link FileStorageException} so the neutral contract never leaks a vendor or
 * I/O type.
 * </p>
 *
 * {@snippet :
 *
 * S3Client client = S3Client.builder()
 *     .endpointOverride(URI.create("https://s3.us-west-1.amazonaws.com"))
 *     .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
 *     .build();
 *
 * FileStoragePort port = new S3FileStorage(client);
 *
 * FileRef ref = port.store(FileStorageRequest.of("invoices", key, "application/pdf", uploadStream));
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @since  0.9.0
 */
public final class S3FileStorage implements FileStoragePort, FileInventorySource {

    /** Prefix of the temporary spool file used when the upload size is unknown. */
    private static final String SPOOL_PREFIX = "ultima-nexus-s3-";

    /** Failure reason shared by the missing-object read and delete paths. */
    private static final String NOT_FOUND = "Object not found";

    /** Failure reason shared by the known-size and unknown-size store paths. */
    private static final String STORE_FAILED = "Failed to store object";

    /** The S3 client every request is issued through. */
    private final S3Client client;

    /**
     * Creates a backend issuing requests through the given S3 client.
     *
     * @param client the configured S3 client, never {@code null}.
     */
    public S3FileStorage(final S3Client client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public FileRef store(final FileStorageRequest request) {

        ensureBucket(request.bucket());

        if (request.size() == null) {

            return storeWithUnknownSize(request);
        }
        return storeWithKnownSize(request);
    }

    @Override
    public FileContent retrieve(final FileRef ref) {

        try {

            final ResponseInputStream<GetObjectResponse> object
                = client.getObject(GetObjectRequest.builder().bucket(ref.bucket()).key(ref.key()).build());
            final GetObjectResponse response = object.response();
            return new FileContent(object, response.contentType(), response.contentLength());
        } catch (final NoSuchKeyException | NoSuchBucketException exception) {

            throw new StoredObjectNotFoundException(failure(NOT_FOUND, ref.bucket(), ref.key()), exception);
        } catch (final S3Exception exception) {

            throw new FileStorageException(failure("Failed to read object", ref.bucket(), ref.key()), exception);
        }
    }

    /**
     * Opens part of the stored object by asking S3 for only those bytes.
     *
     * <p>
     * Overrides the port's read-and-discard default with a ranged
     * {@code GetObject}: the range travels on the request, so the bytes before
     * it never leave the bucket. On a metered object store that is the
     * difference between paying for a seek and paying for the whole object.
     * </p>
     *
     * @param  ref                  the handle to the object.
     * @param  range                the resolved byte interval wanted.
     * @return                      the streamed content covering the range.
     * @throws FileStorageException when the object is missing or unreadable.
     */
    @Override
    public FileContent retrieve(final FileRef ref, final ByteRange range) {

        try {

            final ResponseInputStream<GetObjectResponse> object = client.getObject(GetObjectRequest.builder()
                .bucket(ref.bucket())
                .key(ref.key())
                .range("bytes=" + range.firstByte() + '-' + range.lastByte())
                .build());

            return new FileContent(object, object.response().contentType(), range.length());
        } catch (final NoSuchKeyException | NoSuchBucketException exception) {

            throw new StoredObjectNotFoundException(failure(NOT_FOUND, ref.bucket(), ref.key()), exception);
        } catch (final S3Exception exception) {

            throw new FileStorageException(failure("Failed to read object range", ref.bucket(), ref.key()), exception);
        }
    }

    @Override
    public void delete(final FileRef ref) {

        try {

            client.deleteObject(builder -> builder.bucket(ref.bucket()).key(ref.key()));
        } catch (final NoSuchBucketException exception) {

            throw new StoredObjectNotFoundException(failure(NOT_FOUND, ref.bucket(), ref.key()), exception);
        } catch (final S3Exception exception) {

            throw new FileStorageException(failure("Failed to delete object", ref.bucket(), ref.key()), exception);
        }
    }

    @Override
    public S3FileInventory inventory() {

        return new S3FileInventory(client);
    }

    private FileRef storeWithKnownSize(final FileStorageRequest request) {

        try (InputStream content = request.content()) {

            client.putObject(putRequest(request), RequestBody.fromInputStream(content, request.size()));
            return new FileRef(request.bucket(), request.key());
        } catch (final S3Exception | IOException exception) {

            throw new FileStorageException(failure(STORE_FAILED, request.bucket(), request.key()), exception);
        }
    }

    private FileRef storeWithUnknownSize(final FileStorageRequest request) {

        final Path spool = spool(request);

        try {

            client.putObject(putRequest(request), RequestBody.fromFile(spool));
        } catch (final S3Exception exception) {

            deleteQuietly(spool);
            throw new FileStorageException(failure(STORE_FAILED, request.bucket(), request.key()), exception);
        }
        deleteQuietly(spool);
        return new FileRef(request.bucket(), request.key());
    }

    private static Path spool(final FileStorageRequest request) {

        try (InputStream content = request.content()) {

            final Path spool = Files.createTempFile(SPOOL_PREFIX, null);
            Files.copy(content, spool, StandardCopyOption.REPLACE_EXISTING);
            return spool;
        } catch (final IOException exception) {

            throw new FileStorageException(failure(STORE_FAILED, request.bucket(), request.key()), exception);
        }
    }

    private static PutObjectRequest putRequest(final FileStorageRequest request) {

        return PutObjectRequest.builder()
            .bucket(request.bucket())
            .key(request.key())
            .contentType(request.contentType())
            .build();
    }

    private void ensureBucket(final String bucket) {

        try {

            client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (final NoSuchBucketException exception) {

            client.createBucket(builder -> builder.bucket(bucket));
        } catch (final S3Exception exception) {

            throw new FileStorageException("Failed to resolve bucket '" + bucket + "'", exception);
        }
    }

    private static String failure(final String reason, final String bucket, final String key) {

        return reason + " (bucket '" + bucket + "', key '" + key + "')";
    }

    private static void deleteQuietly(final Path path) {

        try {

            Files.deleteIfExists(path);
        } catch (final IOException ignored) {

            // Best-effort cleanup of the upload spool; any store failure is already being thrown.
        }
    }
}
