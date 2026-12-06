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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the entity types a {@code @GeneratePage} dashboard embeds from the
 * annotation's {@code entities} attribute.
 *
 * <p>
 * The attribute names the source entity types; this helper resolves each to its
 * declaration so the page generator can derive the generated view and accessor
 * class names. A name the compiler cannot resolve is skipped rather than
 * reported: the compiler already fails the build for an unresolvable class
 * literal, so a second diagnostic here would only duplicate it.
 * </p>
 *
 * {@snippet :
 *
 * List<SourceType> entities = EmbeddedEntityResolver.resolve(pageAnnotation, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddedEntityResolver {

    /** The {@code @GeneratePage} entities attribute name. */
    private static final String ENTITIES_ATTR = "entities";

    private EmbeddedEntityResolver() {

        // Not instantiable
    }

    /**
     * Resolves the embedded entity types from a {@code @GeneratePage} annotation.
     *
     * @param  annotation  the {@code @GeneratePage} annotation
     * @param  environment the host compiler services used to resolve each name
     * @return             the embedded entity declarations, in declaration order
     */
    public static List<SourceType> resolve(final SourceAnnotation annotation, final SourceEnvironment environment) {

        final List<SourceType> result = new ArrayList<>();

        for (final String qualifiedName: annotation.classArrayValue(ENTITIES_ATTR)) {

            environment.findType(qualifiedName).ifPresent(result::add);
        }
        return result;
    }
}
