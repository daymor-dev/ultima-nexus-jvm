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

import java.time.DateTimeException;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Decodes one property of a business key from the text a request carried it as.
 *
 * <p>
 * A lookup by business key names its key properties as request fields. Text, identifiers, temporal values, enums and
 * numbers with no protobuf scalar travel as {@code string}, so an unset field is the empty string and a malformed one
 * fails inside the parse. Both are the caller's mistake and are reported as {@code INVALID_ARGUMENT} naming the field,
 * the way {@link GrpcIdCodec} reports a malformed identifier, instead of surfacing as an unclassified server failure.
 * </p>
 *
 * {@snippet :
 *
 * UUID tenantRef = GrpcBusinessKeyCodec.parse("tenant_ref", request.getTenantRef(), UUID::fromString);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcIdCodec
 * @since  0.9.0
 */
public final class GrpcBusinessKeyCodec {

    private GrpcBusinessKeyCodec() {

        // Not instantiable
    }

    /**
     * Decodes a key property from the text a request carried it as.
     *
     * @param  <T>                   the property type.
     * @param  field                 the request field, named in the failure.
     * @param  value                 the carried text.
     * @param  parser                reads the property from its text.
     * @return                       the decoded property value.
     * @throws InvalidInputException when the text is absent or the parser rejects it with an
     *                               {@link IllegalArgumentException} or a {@link DateTimeException}.
     */
    public static <T> T parse(final String field, final @Nullable String value, final Function<String, T> parser) {

        if (value == null || value.isEmpty()) {

            throw new InvalidInputException("The business key field '" + field + "' is required");
        }

        try {

            return parser.apply(value);
        } catch (final IllegalArgumentException | DateTimeException malformed) {

            throw new InvalidInputException(
                "'" + value + "' is not a valid value of the business key field '" + field + "'", malformed);
        }
    }
}
