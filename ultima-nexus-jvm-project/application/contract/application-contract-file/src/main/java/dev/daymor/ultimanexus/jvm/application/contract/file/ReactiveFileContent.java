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
 * A vendor-neutral non-blocking download of a stored object.
 *
 * <p>
 * The reactive twin of {@link FileContent} the active
 * {@link ReactiveFileStoragePort} returns from
 * {@link ReactiveFileStoragePort#retrieve}. It exposes the object as a
 * {@link java.util.concurrent.Flow.Publisher} of {@link ByteBuffer} chunks, so
 * the generated reactive download endpoint streams each chunk straight to the
 * HTTP response as it arrives off the store without buffering the whole object
 * or blocking a thread. Unlike the blocking {@link FileContent}, there is no
 * stream to close: back-pressure and cancellation are carried by the reactive
 * subscription itself. The {@code contentType} is echoed back for the response
 * header, and {@code size} carries the content length when the backend knows it
 * ({@code null} otherwise, so the endpoint omits {@code Content-Length}).
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<ReactiveFileContent> download = reactiveFileStoragePort.retrieve(ref);
 * // The endpoint maps each ReactiveFileContent to a streamed response body.
 * }
 *
 * @param  content     the object content as a stream of byte chunks.
 * @param  contentType the MIME type the object was stored with.
 * @param  size        the content length in bytes, or {@code null} when
 *                     unknown.
 * @author             Malcolm Rozé
 * @see                ReactiveFileStoragePort
 * @see                FileContent
 * @since              0.9.0
 */
public record ReactiveFileContent(Flow.Publisher<ByteBuffer> content, String contentType, @Nullable Long size) {

    /**
     * Canonical constructor enforcing non-null required components.
     *
     * @param content     the object content publisher.
     * @param contentType the MIME type.
     * @param size        the content length, or {@code null}.
     */
    public ReactiveFileContent {

        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(contentType, "contentType");
    }
}
