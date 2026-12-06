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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.math.BigInteger;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Converts between an entity identifier and the text a protobuf message
 * carries it as.
 *
 * <p>
 * proto3 has no UUID and no arbitrary-precision integer, so every
 * identifier travels as a {@code string} in its canonical textual form.
 * That choice keeps the contract readable from any language, but it means
 * the service implementation has to turn the text back into the entity's
 * real key type before calling the use-case core — which is what this
 * does.
 * </p>
 *
 * <p>
 * A value that does not parse is rejected as invalid input rather than
 * surfacing the underlying {@code NumberFormatException}, so a malformed
 * identifier is reported to the caller as a bad argument instead of an
 * internal error.
 * </p>
 *
 * {@snippet :
 *
 * UUID id = GrpcIdCodec.decode(request.getId(), UUID.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcErrorMapper
 * @since  0.9.0
 */
public final class GrpcIdCodec {

    /**
     * How each supported key type is read back from its text.
     *
     * <p>
     * A type absent from the index is carried as its own text, which is
     * what an entity keyed by a {@code String} needs.
     * </p>
     */
    private static final Map<Class<?>, Function<String, Object>> PARSER_BY_ID_TYPE = buildParserIndex();

    private GrpcIdCodec() {

        // Not instantiable
    }

    /**
     * Decodes an identifier from the text a request carried it as.
     *
     * @param  <I>                   the identifier type.
     * @param  value                 the textual identifier.
     * @param  idType                the entity's identifier type.
     * @return                       the decoded identifier.
     * @throws InvalidInputException when the text is blank or does not
     *                               parse as the identifier type.
     */
    public static <I> I decode(final @Nullable String value, final Class<I> idType) {

        if (value == null || value.isBlank()) {

            throw new InvalidInputException("An identifier is required");
        }

        try {

            return idType.cast(parse(value.trim(), idType));
        } catch (final IllegalArgumentException malformed) {

            throw new InvalidInputException("'" + value + "' is not a valid " + idType.getSimpleName() + " identifier",
                malformed);
        }
    }

    /**
     * Encodes an identifier as the text a response carries it as.
     *
     * <p>
     * A {@code null} identifier becomes the empty string, because proto3
     * has no null: an absent value and an empty one are the same on the
     * wire.
     * </p>
     *
     * @param  id the identifier, or {@code null}.
     * @return    the textual identifier, never {@code null}.
     */
    public static String encode(final @Nullable Object id) {

        if (id == null) {

            return "";
        }
        return String.valueOf(id);
    }

    private static Object parse(final String value, final Class<?> idType) {

        final Function<String, Object> parser = PARSER_BY_ID_TYPE.get(idType);

        if (parser == null) {

            return value;
        }
        return parser.apply(value);
    }

    private static Map<Class<?>, Function<String, Object>> buildParserIndex() {

        final Map<Class<?>, Function<String, Object>> index = new LinkedHashMap<>();
        index.put(UUID.class, UUID::fromString);
        index.put(Long.class, Long::valueOf);
        index.put(Integer.class, Integer::valueOf);
        index.put(BigInteger.class, BigInteger::new);
        return Collections.unmodifiableMap(index);
    }
}
