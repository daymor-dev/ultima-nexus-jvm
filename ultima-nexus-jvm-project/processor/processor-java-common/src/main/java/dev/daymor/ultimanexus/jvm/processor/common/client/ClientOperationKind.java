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

package dev.daymor.ultimanexus.jvm.processor.common.client;

/**
 * How a planned client operation moves its payload across the wire.
 *
 * <p>
 * Most operations exchange encoded values: a request body is serialised and
 * a response body is decoded. A few do not, and a client emitter must render
 * them differently — an upload sends a file as a {@code multipart/form-data}
 * part, a download hands the response to the caller as a byte stream rather
 * than decoding it, and a reference resolves the request without sending it,
 * so a component that fetches for itself (a media player, an image view) can
 * open its own connection.
 * </p>
 *
 * <p>
 * The kind is set by the planner that decides the operation, so an emitter
 * never infers it from the method name. A name is a rendering choice that
 * changes with the declaration — a second attachment is called
 * {@code uploadArtworkFile}, not {@code uploadFile} — while the kind does not.
 * </p>
 *
 * {@snippet :
 *
 * if (operation.kind() == ClientOperationKind.DOWNLOAD) {
 *
 *     return "transport.sendForStream(request, consume)";
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationDescriptor
 * @since  0.9.0
 */
public enum ClientOperationKind {

    /** An encoded request body, if any, and a decoded response body, if any. */
    EXCHANGE,

    /** The request body is a file sent as a multipart part; the response is decoded. */
    UPLOAD,

    /** The response is streamed to the caller as bytes and never decoded. */
    DOWNLOAD,

    /**
     * The request is resolved to a fetchable address and credential but never sent.
     *
     * <p>
     * Only a client whose transport can resolve without sending renders it; any other client skips
     * it rather than rendering a call it cannot make.
     * </p>
     */
    REFERENCE
}
