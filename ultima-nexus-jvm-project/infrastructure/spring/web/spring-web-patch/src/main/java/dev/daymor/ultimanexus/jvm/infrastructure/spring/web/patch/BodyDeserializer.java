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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import java.io.IOException;

/**
 * Functional interface that decouples the PATCH parsers from any
 * specific JSON library.
 *
 * <p>
 * The {@code spring-web-patch} module owns the wire-format
 * dispatch and per-strategy validation logic but has no opinion
 * on which JSON library deserializes the raw bytes. Concrete
 * adapters in the configuration layer wire either Jackson's
 * {@code ObjectMapper} or DSL-JSON's {@code DslJson} as a
 * {@code BodyDeserializer} bean — the parsers consume that bean
 * via constructor injection.
 * </p>
 *
 * {@snippet :
 *
 * BodyDeserializer jacksonBacked = new BodyDeserializer() {
 *
 *     @Override
 *     public <T> T deserialize(final byte[] body, final Class<T> type) throws IOException {
 *
 *         return objectMapper.readValue(body, type);
 *     }
 * };
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface BodyDeserializer {

    /**
     * Deserializes the given raw HTTP body into an instance of
     * {@code type}.
     *
     * @param  <T>         The target type.
     * @param  body        Raw HTTP body bytes (never empty — callers
     *                     guard against empty payloads).
     * @param  type        The target Java type.
     * @return             The deserialized instance.
     * @throws IOException When the underlying library fails to parse
     *                     the payload (malformed JSON, type mismatch,
     *                     etc.).
     */
    <T> T deserialize(byte[] body, Class<T> type) throws IOException;
}
