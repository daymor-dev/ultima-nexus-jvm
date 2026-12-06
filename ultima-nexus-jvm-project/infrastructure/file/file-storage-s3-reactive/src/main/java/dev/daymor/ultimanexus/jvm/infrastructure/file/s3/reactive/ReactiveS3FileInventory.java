/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive;

import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Spliterators;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

/**
 * Lists, describes and removes the objects of an S3-compatible store through the async client.
 *
 * <p>
 * The inventory is an administrator's tool, run from a command or a job, never on a request thread, so it waits
 * for each answer (bounded by a timeout) instead of exposing a reactive surface. A listing asks for one page of
 * keys at a time and for the next only when the previous one is consumed, so a bucket of any size is read in
 * constant memory. A bucket that does not exist lists nothing and removing from it removes nothing; every other
 * vendor failure becomes a {@link FileStorageException}.
 * </p>
 *
 * {@snippet :
 *
 * FileInventoryPort inventory = new ReactiveS3FileInventory(asyncClient);
 *
 * try (Stream<StoredObject> objects = inventory.list("invoices")) {
 *
 *     objects.forEach(System.out::println);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileInventoryPort
 * @since  0.9.0
 */
public final class ReactiveS3FileInventory implements FileInventoryPort {

    /** The HTTP status an absent object answers. */
    private static final int NOT_FOUND = 404;

    /** How long one request may take. */
    private static final Duration REQUEST_TIMEOUT = Duration.ofMinutes(1);

    /** The S3 async client the store is reached through. */
    private final S3AsyncClient client;

    /**
     * Creates the inventory of a store.
     *
     * @param client the async S3 client, never {@code null}.
     */
    public ReactiveS3FileInventory(final S3AsyncClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Stream<StoredObject> list(final String bucket) {

        Objects.requireNonNull(bucket, "bucket");

        return StreamSupport.stream(new Pages(bucket), false);
    }

    @Override
    public Optional<StoredObject> stat(final String bucket, final String key) {

        try {

            final HeadObjectResponse head
                = await(client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build()));

            return Optional.of(new StoredObject(key, head.contentLength(), head.lastModified()));
        } catch (final NoSuchKeyException | NoSuchBucketException exception) {

            return Optional.empty();
        } catch (final S3Exception exception) {

            if (exception.statusCode() == NOT_FOUND) {

                return Optional.empty();
            }
            throw new FileStorageException(failure("Failed to describe object", bucket, key), exception);
        }
    }

    @Override
    public void remove(final String bucket, final String key) {

        try {

            await(client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build()));
        } catch (final NoSuchBucketException ignored) {

            // Nothing to remove: a bucket that does not exist holds no object.
        } catch (final S3Exception exception) {

            throw new FileStorageException(failure("Failed to remove object", bucket, key), exception);
        }
    }

    // Waits for an answer and rethrows the SDK's own exception, so the callers translate it as the blocking client
    // does.
    @SuppressWarnings("PMD.PreserveStackTrace")
    private static <T> T await(final CompletableFuture<T> future) {

        try {

            return future.get(REQUEST_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (final ExecutionException exception) {

            // The SDK's own exception is what the callers translate, as they do for the blocking client; it is
            // rethrown as it is, so nothing of it is lost. Anything else is a store that could not be reached.
            if (exception.getCause() instanceof S3Exception s3) {

                throw s3;
            }
            throw new FileStorageException("The store did not answer", exception);
        } catch (final InterruptedException exception) {

            Thread.currentThread().interrupt();
            throw new FileStorageException("Interrupted while waiting for the store", exception);
        } catch (final TimeoutException exception) {

            future.cancel(true);
            throw new FileStorageException("The store did not answer in " + REQUEST_TIMEOUT, exception);
        }
    }

    private static String failure(final String reason, final String bucket, final String key) {

        return reason + " (bucket '" + bucket + "', key '" + key + "')";
    }

    /** The pages of one bucket, read as they are consumed. */
    private final class Pages extends Spliterators.AbstractSpliterator<StoredObject> {

        /** The bucket being listed. */
        private final String bucket;

        /** The objects of the page being consumed. */
        private Iterator<S3Object> page = List.<S3Object>of().iterator();

        /** The token of the next page, or {@code null} for the first. */
        private @Nullable String token;

        /** Whether another page may exist. */
        private boolean more = true;

        Pages(final String bucket) {

            super(Long.MAX_VALUE, ORDERED | NONNULL);
            this.bucket = bucket;
        }

        @Override
        public boolean tryAdvance(final Consumer<? super StoredObject> action) {

            while (!page.hasNext()) {

                if (!more) {

                    return false;
                }
                fetch();
            }
            final S3Object object = page.next();

            action.accept(new StoredObject(object.key(), object.size(), object.lastModified()));
            return true;
        }

        private void fetch() {

            try {

                final ListObjectsV2Response response = await(client
                    .listObjectsV2(ListObjectsV2Request.builder().bucket(bucket).continuationToken(token).build()));

                page = response.contents().iterator();
                token = response.nextContinuationToken();
                more = Boolean.TRUE.equals(response.isTruncated()) && token != null;
            } catch (final NoSuchBucketException exception) {

                more = false;
            } catch (final S3Exception exception) {

                more = false;
                throw new FileStorageException("Failed to list bucket '" + bucket + "'", exception);
            }
        }
    }
}
