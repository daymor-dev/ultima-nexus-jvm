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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The wire protocol a {@link ExposeStream} change feed is delivered
 * over.
 *
 * <p>
 * A change feed is one-way — the server pushes, the client listens — so
 * {@link #SSE} is the default: HTTP-native, proxy-friendly, and
 * auto-reconnecting through the {@code Last-Event-ID} header, with no
 * extra protocol. {@link #WEBSOCKET} is the opt-in for a deployment that
 * already speaks WebSocket to the client or needs a duplex channel; it
 * delivers the same change events over a socket instead.
 * </p>
 *
 * {@snippet :
 * @ExposeStream(transport = StreamTransport.SSE)
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ExposeStream
 * @since  0.9.0
 */
public enum StreamTransport {

    /**
     * Server-Sent Events over HTTP — the one-way default a change feed
     * needs, streamed as {@code text/event-stream} with auto-reconnect.
     */
    SSE,

    /**
     * A WebSocket channel — the opt-in for a deployment already speaking
     * WebSocket or needing a duplex connection.
     */
    WEBSOCKET
}
