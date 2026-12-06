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
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Parser for the partial-DTO patch wire format
 * ({@code application/json}).
 *
 * <p>
 * Deserializes the HTTP body into the entity's typed DTO and
 * wraps it in a {@link MergeDtoPatch}. Each entity gets its own
 * parser instance, parameterised by the DTO {@link Class} —
 * matching the framework's compile-time-typed code-path
 * convention.
 * </p>
 *
 * {@snippet :
 *
 * MergeDtoPatchParser<CompanyPartialDto> parser
 *     = new MergeDtoPatchParser<>(jacksonDeserializer, CompanyPartialDto.class);
 *
 * MergeDtoPatch<CompanyPartialDto> patch = parser.parse(httpBody);
 * }
 *
 * @param  <T> The partial-DTO type the entity exposes for PATCH.
 * @author     Malcolm Rozé
 * @see        MergeDtoPatch
 * @since      0.9.0
 */
public final class MergeDtoPatchParser<T> implements PatchParser<MergeDtoPatch<T>> {

    /** The serializer-agnostic body deserializer. */
    private final BodyDeserializer deserializer;

    /** The Java type the body deserializes to. */
    private final Class<T> partialType;

    /**
     * Creates a parser for the given partial-DTO type.
     *
     * @param deserializer The serializer-agnostic body deserializer.
     * @param partialType  The Java type the body deserializes to.
     */
    public MergeDtoPatchParser(final BodyDeserializer deserializer, final Class<T> partialType) {

        this.deserializer = Objects.requireNonNull(deserializer, "deserializer");
        this.partialType = Objects.requireNonNull(partialType, "partialType");
    }

    @Override
    public PatchStrategy strategy() {

        return PatchStrategy.MERGE_DTO;
    }

    @Override
    public MergeDtoPatch<T> parse(final byte[] body) {

        Objects.requireNonNull(body, "body");

        if (body.length == 0) {

            throw new InvalidPatchOperationException("Empty body for partial-DTO patch");
        }

        try {

            return MergeDtoPatch.of(deserializer.deserialize(body, partialType));
        } catch (final IOException cause) {

            throw new InvalidPatchOperationException(
                "Failed to parse partial-DTO body for type " + partialType.getSimpleName(), cause);
        }
    }
}
