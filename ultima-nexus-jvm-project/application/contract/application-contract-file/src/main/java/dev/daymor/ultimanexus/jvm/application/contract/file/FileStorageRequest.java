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

import java.io.InputStream;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral request to store an object.
 *
 * <p>
 * The immutable carrier the generated upload endpoint hands to
 * {@link FileStoragePort#store}. It names the target {@code bucket}, the
 * {@code key} to store under, the {@code contentType} the object was uploaded
 * with, and the {@code content} as an {@link InputStream}. Content crosses the
 * seam as a stream, never a byte array, so a large upload never materializes
 * in the heap; the active backend consumes the stream and is responsible for
 * closing it. An optional {@code size} lets a backend that needs the length up
 * front (a single-shot S3 {@code PUT}) avoid buffering — {@code null} when the
 * length is unknown.
 * </p>
 *
 * {@snippet :
 *
 * FileStorageRequest request = new FileStorageRequest("invoices", key, "application/pdf", uploadStream, uploadSize);
 *
 * FileRef ref = fileStoragePort.store(request);
 * }
 *
 * @param  bucket      the target bucket.
 * @param  key         the object key to store under.
 * @param  contentType the MIME type the object was uploaded with.
 * @param  content     the object content; the active backend consumes and
 *                     closes it.
 * @param  size        the content length in bytes, or {@code null} when
 *                     unknown.
 * @author             Malcolm Rozé
 * @see                FileStoragePort
 * @since              0.9.0
 */
public record FileStorageRequest(
    String bucket, String key, String contentType, InputStream content, @Nullable Long size) {

    /**
     * Canonical constructor enforcing non-null required components.
     *
     * @param bucket      the target bucket.
     * @param key         the object key.
     * @param contentType the MIME type.
     * @param content     the object content stream.
     * @param size        the content length, or {@code null}.
     */
    public FileStorageRequest {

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
     * @param  content     the object content stream.
     * @return             the request.
     */
    public static FileStorageRequest of(
        final String bucket, final String key, final String contentType, final InputStream content) {

        return new FileStorageRequest(bucket, key, contentType, content, null);
    }
}
