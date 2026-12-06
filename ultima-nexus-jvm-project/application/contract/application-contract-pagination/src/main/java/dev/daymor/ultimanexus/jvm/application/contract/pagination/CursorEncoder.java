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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

/**
 * SPI for serialising and deserialising opaque cursor strings used
 * in cursor-based pagination.
 *
 * <p>
 * A {@code CursorEncoder} converts between
 * {@link PageRequest.Cursor} instances and the opaque {@code String}
 * tokens that travel over the HTTP wire. The contract is
 * deliberately framework-agnostic: persistence and web layers
 * depend on this interface only, never on a concrete encoding.
 * </p>
 *
 * <p>
 * Tokens produced by {@link #encode(PageRequest.Cursor)} must be
 * URL-safe (no characters that require percent-encoding when
 * placed in a query parameter) and tamper-resistant (clients
 * should not be able to forge a cursor that targets unintended
 * data). The default Spring infrastructure implementation is
 * Base64-URL-safe JSON; alternative encoders (signed, encrypted,
 * compressed) can be wired in by registering a competing
 * {@code CursorEncoder} bean.
 * </p>
 *
 * {@snippet :
 *
 * PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(Map.of(
 *
 *     "name", "Alice",
 *
 *     "id", 42L));
 *
 * String token = encoder.encode(cursor);
 *
 * PageRequest.Cursor roundTrip = encoder.decode(token);
 * }
 *
 * @author Malcolm Rozé
 * @see    PageRequest.Cursor
 * @since  0.9.0
 */
public interface CursorEncoder {

    /**
     * Serialises the given cursor into an opaque, URL-safe token.
     *
     * @param  cursor The cursor to encode; must not be
     *                {@code null}.
     * @return        An opaque string token. Implementations must
     *                guarantee that
     *                {@link #decode(String) decode}({@code encode(c)})
     *                returns a cursor equivalent to {@code c}.
     */
    String encode(PageRequest.Cursor cursor);

    /**
     * Deserialises an opaque token back into a
     * {@link PageRequest.Cursor}.
     *
     * @param  token                    The opaque token to decode;
     *                                  must not be {@code null} or
     *                                  blank.
     * @return                          The decoded cursor.
     * @throws IllegalArgumentException if {@code token} is not a
     *                                  valid cursor token (wrong
     *                                  format, corrupted payload,
     *                                  failed signature check,
     *                                  ...).
     */
    PageRequest.Cursor decode(String token);
}
