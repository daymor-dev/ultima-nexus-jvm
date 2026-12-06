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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Scans a source type's record components for business-key
 * markers and resolves a {@link BusinessKeyConfig}.
 *
 * <p>
 * Accepts either the framework's {@code @BusinessKey} annotation
 * or a user-placed Hibernate {@code @NaturalId} as equivalent
 * markers — the framework treats user-placed {@code @NaturalId}
 * as an implicit business key so that escape-hatch usage still
 * gets the auto-unique-constraint. The {@code cached} flag is
 * enabled when any {@code @BusinessKey(cached = true)} is
 * declared.
 * </p>
 *
 * {@snippet :
 *
 * BusinessKeyConfig config = BusinessKeyConfigResolver.resolve(typeElement);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class BusinessKeyConfigResolver {

    /** The FQN of the framework {@code @BusinessKey} annotation. */
    private static final String BUSINESS_KEY_FQN = "dev.daymor.ultimanexus.jvm.annotation.BusinessKey";

    /** The {@code cached} attribute name. */
    private static final String CACHED_ATTR = "cached";

    private BusinessKeyConfigResolver() {}

    /**
     * Resolves the business-key config by scanning record components
     * for the framework {@code @BusinessKey} marker and delegating
     * to registered SPI extensions for vendor markers (for example,
     * Hibernate's {@code @NaturalId}).
     *
     * @param  typeElement the annotated type element
     * @param  extensions  the SPI extension registry
     * @return             the resolved business-key config
     */
    public static BusinessKeyConfig resolve(final SourceType typeElement, final EntityGenerationExtensions extensions) {

        final List<String> fieldNames = new ArrayList<>();
        boolean cached = false;

        for (final SourceProperty component: typeElement.properties()) {

            final MarkerDetection detection = detectMarker(component, extensions);

            if (detection.present) {

                fieldNames.add(component.simpleName());

                if (detection.cached) {

                    cached = true;
                }
            }
        }

        if (fieldNames.isEmpty()) {

            return BusinessKeyConfig.EMPTY;
        }
        return new BusinessKeyConfig(fieldNames, cached);
    }

    private static
        MarkerDetection detectMarker(final SourceProperty component, final EntityGenerationExtensions extensions) {

        final Optional<SourceAnnotation> explicit = component.annotation(BUSINESS_KEY_FQN);

        if (explicit.isPresent()) {

            return new MarkerDetection(true, readCached(explicit.get()));
        }
        final boolean implicit = component.annotations()
            .stream()
            .anyMatch(mirror -> extensions.anyMatch(ext -> ext.isImplicitBusinessKey(mirror)));

        if (implicit) {

            return new MarkerDetection(true, false);
        }
        return MarkerDetection.ABSENT;
    }

    private static boolean readCached(final SourceAnnotation annotation) {

        return annotation.booleanValue(CACHED_ATTR).orElse(false);
    }

    /**
     * The result of scanning a single record component for a
     * business-key marker.
     *
     * @param present whether a business-key marker was found
     * @param cached  whether the marker opts into
     *                {@code @NaturalIdCache}
     */
    private record MarkerDetection(boolean present, boolean cached) {

        /** Sentinel for "no marker present". */
        static final MarkerDetection ABSENT = new MarkerDetection(false, false);
    }
}
