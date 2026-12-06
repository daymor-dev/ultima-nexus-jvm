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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.util.ArrayList;
import java.util.List;

import org.springframework.core.convert.ConversionException;
import org.springframework.core.convert.ConversionService;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Converts the raw identifiers of a bulk patch envelope to the entity's identifier type.
 *
 * <p>
 * The same conversion and the same messages as the blocking {@code MvcControllerPatchAll}: an identifier that
 * does not convert refuses the whole request with {@code 400}, naming the envelope position.
 * </p>
 *
 * {@snippet :
 *
 * List<UUID> ids = PatchTargetIds.convert(envelope.targetIds(), conversionService, UUID.class);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PatchTargetIds {

    /** Prefix of the message naming the envelope item whose identifier could not be converted. */
    private static final String FAILURE_PREFIX = "PATCH_ALL envelope items[";

    /** Suffix of the message naming the identifier type that could not be produced. */
    private static final String FAILURE_SUFFIX = "].id could not be converted to ";

    private PatchTargetIds() {

        // Not instantiable
    }

    /**
     * Converts every raw identifier.
     *
     * @param  <I>               The identifier type.
     * @param  rawIds            the identifiers as deserialized.
     * @param  conversionService the converter.
     * @param  idType            the identifier class.
     * @return                   the typed identifiers, in order.
     */
    static <I> List<I> convert(
        final List<Object> rawIds, final ConversionService conversionService, final Class<I> idType) {

        final List<I> typed = new ArrayList<>(rawIds.size());

        for (int index = 0; index < rawIds.size(); index++) {

            try {

                final I converted = conversionService.convert(rawIds.get(index), idType);

                if (converted == null) {

                    throw new InvalidInputException(
                        FAILURE_PREFIX + index + FAILURE_SUFFIX + idType.getSimpleName() + " (got null)");
                }
                typed.add(converted);
            } catch (final ConversionException cause) {

                throw new InvalidInputException(FAILURE_PREFIX + index + FAILURE_SUFFIX + idType.getSimpleName(),
                    cause);
            }
        }
        return typed;
    }
}
