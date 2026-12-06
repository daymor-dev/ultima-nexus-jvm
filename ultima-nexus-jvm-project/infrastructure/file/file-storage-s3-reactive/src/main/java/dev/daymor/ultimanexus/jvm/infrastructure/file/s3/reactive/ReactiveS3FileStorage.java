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

package dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.reactivestreams.FlowAdapters;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Mono;
import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.core.async.AsyncResponseTransformer;
import software.amazon.awssdk.core.async.ResponsePublisher;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventorySource;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStorageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * {@link ReactiveFileStoragePort} backed by any S3-compatible object store.
 *
 * <p>
 * The reactive twin of {@code S3FileStorage}: fulfils the vendor-neutral
 * reactive file-storage contract through the AWS SDK v2 {@link S3AsyncClient}.
 * Uploads stream to the store through
 * {@link AsyncRequestBody#fromPublisher(Publisher)} so a chunk is sent the
 * moment it arrives and a large object is never buffered on the heap; downloads
 * stream straight off the store's response through
 * {@link AsyncResponseTransformer#toPublisher()}. Because the client is created
 * with an endpoint override and path-style access, the same backend speaks to
 * AWS S3, Google Cloud Storage, Oracle Cloud, MinIO, or Backblaze B2 — the
 * provider is a matter of configuration, not code. The framework's logical
 * bucket maps to an S3 bucket and is created on first write if missing.
 * </p>
 *
 * <p>
 * The AWS async client speaks the {@code reactive-streams}
 * {@link Publisher} of {@link ByteBuffer}; this backend bridges it to the
 * neutral {@link java.util.concurrent.Flow.Publisher} with
 * {@link FlowAdapters}, and confines Reactor to its own boundary conversions,
 * so the port never leaks a vendor or reactive-library type.
 * </p>
 *
 * {@snippet :
 *
 * S3AsyncClient client = S3AsyncClient.builder()
 *     .endpointOverride(URI.create("https://s3.us-west-1.amazonaws.com"))
 *     .forcePathStyle(true)
 *     .build();
 *
 * ReactiveFileStoragePort port = new ReactiveS3FileStorage(client);
 *
 * Flow.Publisher<FileRef> ref
 *     = port.store(ReactiveFileStorageRequest.of("invoices", key, "application/pdf", byteChunks));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileStoragePort
 * @since  0.9.0
 */
public final class ReactiveS3FileStorage implements ReactiveFileStoragePort, FileInventorySource {

    /** Failure reason shared by the missing-object read and delete paths. */
    private static final String NOT_FOUND = "Object not found";

    /** The S3 async client every request is issued through. */
    private final S3AsyncClient client;

    /**
     * Creates a backend issuing requests through the given async S3 client.
     *
     * @param client the configured async S3 client, never {@code null}.
     */
    public ReactiveS3FileStorage(final S3AsyncClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<FileRef> store(final ReactiveFileStorageRequest request) {

        final Publisher<ByteBuffer> body = FlowAdapters.toPublisher(request.content());
        final AsyncRequestBody requestBody = AsyncRequestBody.fromPublisher(body);

        final Mono<FileRef> stored = ensureBucket(request.bucket())
            .then(Mono.fromFuture(() -> client.putObject(putRequest(request), requestBody)))
            .thenReturn(new FileRef(request.bucket(), request.key()))
            .onErrorMap(error -> !(error instanceof FileStorageException),
                error -> StoreFailures.failed("Failed to store object", request.bucket(), request.key(), error));

        return ReactorFlow.toFlow(stored);
    }

    @Override
    public ReactiveS3FileInventory inventory() {

        return new ReactiveS3FileInventory(client);
    }

    @Override
    public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref) {

        final Mono<ReactiveFileContent> content
            = Mono.fromFuture(() -> client.getObject(getRequest(ref), AsyncResponseTransformer.toPublisher()))
                .map(ReactiveS3FileStorage::toContent)
                .onErrorMap(this::missing, error -> StoreFailures.missing(NOT_FOUND, ref.bucket(), ref.key(), error))
                .onErrorMap(error -> !(error instanceof FileStorageException),
                    error -> StoreFailures.failed("Failed to read object", ref.bucket(), ref.key(), error));

        return ReactorFlow.toFlow(content);
    }

    /**
     * Opens part of the stored object by asking S3 for only those bytes.
     *
     * <p>
     * The range travels on the request, so the bytes before it never leave the
     * bucket. On a metered object store that is the difference between paying
     * for a seek and paying for the whole object.
     * </p>
     *
     * @param  ref   the handle to the object.
     * @param  range the resolved byte interval wanted.
     * @return       a publisher emitting the content covering the range.
     */
    @Override
    public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref, final ByteRange range) {

        final Mono<ReactiveFileContent> content
            = Mono.fromFuture(() -> client.getObject(rangedRequest(ref, range), AsyncResponseTransformer.toPublisher()))
                .map(ReactiveS3FileStorage::toContent)
                .onErrorMap(this::missing, error -> StoreFailures.missing(NOT_FOUND, ref.bucket(), ref.key(), error))
                .onErrorMap(error -> !(error instanceof FileStorageException),
                    error -> StoreFailures.failed("Failed to read object range", ref.bucket(), ref.key(), error));

        return ReactorFlow.toFlow(content);
    }

    @Override
    public Flow.Publisher<Void> delete(final FileRef ref) {

        final Mono<Void> deleted
            = Mono.fromFuture(() -> client.deleteObject(builder -> builder.bucket(ref.bucket()).key(ref.key())))
                .onErrorMap(NoSuchBucketException.class,
                    error -> StoreFailures.missing(NOT_FOUND, ref.bucket(), ref.key(), error))
                .onErrorMap(error -> !(error instanceof FileStorageException),
                    error -> StoreFailures.failed("Failed to delete object", ref.bucket(), ref.key(), error))
                .then();

        return ReactorFlow.toFlow(deleted);
    }

    private static ReactiveFileContent toContent(final ResponsePublisher<GetObjectResponse> response) {

        final GetObjectResponse metadata = response.response();
        final Flow.Publisher<ByteBuffer> content = FlowAdapters.toFlowPublisher(response);
        return new ReactiveFileContent(content, metadata.contentType(), metadata.contentLength());
    }

    private Mono<Void> ensureBucket(final String bucket) {

        return Mono.fromFuture(() -> client.headBucket(builder -> builder.bucket(bucket)))
            .then()
            .onErrorResume(NoSuchBucketException.class,
                error -> Mono.fromFuture(() -> client.createBucket(builder -> builder.bucket(bucket))).then());
    }

    private boolean missing(final Throwable throwable) {

        return throwable instanceof NoSuchKeyException || throwable instanceof NoSuchBucketException;
    }

    private static PutObjectRequest putRequest(final ReactiveFileStorageRequest request) {

        final PutObjectRequest.Builder builder
            = PutObjectRequest.builder().bucket(request.bucket()).key(request.key()).contentType(request.contentType());

        if (request.size() != null) {

            builder.contentLength(request.size());
        }
        return builder.build();
    }

    private static GetObjectRequest rangedRequest(final FileRef ref, final ByteRange range) {

        return GetObjectRequest.builder()
            .bucket(ref.bucket())
            .key(ref.key())
            .range("bytes=" + range.firstByte() + '-' + range.lastByte())
            .build();
    }

    private static GetObjectRequest getRequest(final FileRef ref) {

        return GetObjectRequest.builder().bucket(ref.bucket()).key(ref.key()).build();
    }
}
