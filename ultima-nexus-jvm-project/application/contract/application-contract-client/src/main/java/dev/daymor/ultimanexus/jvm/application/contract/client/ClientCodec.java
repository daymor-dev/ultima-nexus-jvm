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
 * Encodes request bodies and decodes response bodies for a
 * {@link ClientTransport} that does its own serialization.
 *
 * <p>
 * A transport built on a raw HTTP library (the JDK {@code HttpClient}, for
 * example) has no built-in message conversion, so it serializes through this
 * neutral codec rather than depending on a specific JSON library. Keeping the
 * codec an interface means a standalone consumer supplies whatever JSON stack it
 * already uses — Jackson, Gson, JSON-B — without the transport module pinning
 * one. A transport whose HTTP library already converts bodies (Spring's
 * {@code RestClient}) does not need a codec at all.
 * </p>
 *
 * {@snippet :
 *
 * ClientCodec codec = new JacksonClientCodec(objectMapper);
 *
 * String json = codec.encode(request);
 *
 * CompanyResponse company = codec.decode(json, CompanyResponse.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientTransport
 * @since  0.9.0
 */
public interface ClientCodec {

    /**
     * Encodes a request body to its wire representation.
     *
     * @param  body            the body to encode, never {@code null}.
     * @return                 the encoded wire representation, never
     *                         {@code null}.
     * @throws ClientException when encoding fails.
     */
    String encode(Object body);

    /**
     * Decodes a response body into the requested type.
     *
     * @param  content         the wire representation, never {@code null}.
     * @param  type            the type to decode into, never {@code null}.
     * @param  <T>             the decoded type.
     * @return                 the decoded value, or {@code null} when the
     *                         content is empty.
     * @throws ClientException when decoding fails.
     */
    <T> @Nullable T decode(String content, Class<T> type);

    /**
     * Decodes a response body into a list of the given element type.
     *
     * @param  content         the wire representation, never {@code null}.
     * @param  elementType     the list element type, never {@code null}.
     * @param  <E>             the element type.
     * @return                 the decoded list, never {@code null}, possibly
     *                         empty.
     * @throws ClientException when decoding fails.
     */
    <E> List<E> decodeList(String content, Class<E> elementType);

    /**
     * Decodes a paged response envelope into a {@link ClientPage} of the given
     * element type.
     *
     * <p>
     * Tolerates the framework's HAL paged envelope — content under
     * {@code _embedded.<rel>} and metadata under {@code page} — as well as a
     * plain {@code content} array, so a generated client's list call returns a
     * neutral page regardless of the server's pagination rendering.
     * </p>
     *
     * @param  content         the wire representation, never {@code null}.
     * @param  elementType     the page element type, never {@code null}.
     * @param  <E>             the element type.
     * @return                 the decoded page, never {@code null}.
     * @throws ClientException when decoding fails.
     */
    <E> ClientPage<E> decodePage(String content, Class<E> elementType);
}
