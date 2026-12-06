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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Decodes a raw response body into the type a {@link ClientRequest} declared,
 * dispatching over scalar, list, and paged responses.
 *
 * <p>
 * Shared by every transport that decodes a response through a
 * {@link ClientCodec}, so the scalar / {@code List} / {@code ClientPage}
 * dispatch lives in one place rather than being duplicated per transport. A
 * request whose {@code responseType} is {@code ClientPage} decodes through
 * {@link ClientCodec#decodePage}, {@code List} through
 * {@link ClientCodec#decodeList}, and anything else through
 * {@link ClientCodec#decode}, each using the request's element type where a
 * container is involved.
 * </p>
 *
 * {@snippet :
 *
 * Object body = ClientBodyDecoder.decode(codec, request, rawBody);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientCodec
 * @since  0.9.0
 */
public final class ClientBodyDecoder {

    private ClientBodyDecoder() {

        // Not instantiable
    }

    /**
     * Decodes the raw body per the request's declared response type.
     *
     * @param  codec   the codec to decode through, never {@code null}.
     * @param  request the request declaring the expected response, never
     *                 {@code null}.
     * @param  body    the raw response body, or {@code null} when the response
     *                 carried none.
     * @return         the decoded body, or {@code null} when no body is
     *                 expected or present.
     */
    public static @Nullable
        Object decode(final ClientCodec codec, final ClientRequest request, @Nullable final String body) {

        final @Nullable Class<?> responseType = request.responseType();

        if (responseType == null || body == null || body.isEmpty()) {

            return null;
        }
        return decodeBody(codec, request, body, responseType);
    }

    private static @Nullable Object decodeBody(
        final ClientCodec codec, final ClientRequest request, final String body, final Class<?> responseType) {

        final @Nullable Class<?> elementType = request.elementType();

        if (elementType != null && ClientPage.class.equals(responseType)) {

            return codec.decodePage(body, elementType);
        }

        if (elementType != null && List.class.equals(responseType)) {

            return codec.decodeList(body, elementType);
        }
        return codec.decode(body, responseType);
    }
}
