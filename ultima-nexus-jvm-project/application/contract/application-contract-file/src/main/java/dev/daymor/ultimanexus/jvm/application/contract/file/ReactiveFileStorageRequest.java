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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral request to store an object non-blocking.
 *
 * <p>
 * The reactive twin of {@link FileStorageRequest} the generated reactive
 * upload endpoint hands to {@link ReactiveFileStoragePort#store}. It names the
 * target {@code bucket}, the {@code key} to store under, and the
 * {@code contentType}, but carries the payload as a
 * {@link java.util.concurrent.Flow.Publisher} of {@link ByteBuffer} chunks
 * rather than an {@link java.io.InputStream}. The publisher is the vendor-
 * neutral currency both a Spring {@code DataBuffer} stream and an AWS
 * {@code ByteBuffer} stream bridge to, so a chunk of an upload is written to
 * the store the moment it arrives off the wire and no thread blocks waiting for
 * the whole payload. An optional {@code size} lets a backend that needs the
 * length up front avoid buffering — {@code null} when the length is unknown.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveFileStorageRequest request
 *     = new ReactiveFileStorageRequest("invoices", key, "application/pdf", byteChunks, uploadSize);
 *
 * Flow.Publisher<FileRef> ref = reactiveFileStoragePort.store(request);
 * }
 *
 * @param  bucket      the target bucket.
 * @param  key         the object key to store under.
 * @param  contentType the MIME type the object was uploaded with.
 * @param  content     the object content as a stream of byte chunks; the active
 *                     backend consumes it.
 * @param  size        the content length in bytes, or {@code null} when
 *                     unknown.
 * @author             Malcolm Rozé
 * @see                ReactiveFileStoragePort
 * @see                FileStorageRequest
 * @since              0.9.0
 */
public record ReactiveFileStorageRequest(
    String bucket, String key, String contentType, Flow.Publisher<ByteBuffer> content, @Nullable Long size) {

    /**
     * Canonical constructor enforcing non-null required components.
     *
     * @param bucket      the target bucket.
     * @param key         the object key.
     * @param contentType the MIME type.
     * @param content     the object content publisher.
     * @param size        the content length, or {@code null}.
     */
    public ReactiveFileStorageRequest {

        Objects.requireNonNull(bucket, "bucket");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(contentType, "contentType");
        Objects.requireNonNull(content, "content");
    }

    /**
     * Creates a request with an unknown content length.
     *
     * @param  bucket      the target bucket.
     * @param  key         the object key.
     * @param  contentType the MIME type.
     * @param  content     the object content publisher.
     * @return             the request.
     */
    public static ReactiveFileStorageRequest of(
        final String bucket, final String key, final String contentType, final Flow.Publisher<ByteBuffer> content) {

        return new ReactiveFileStorageRequest(bucket, key, contentType, content, null);
    }
}
