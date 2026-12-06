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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the collections of simple values held inside an entity's
 * generated embeddables.
 *
 * <p>
 * A {@code List<String>} member of an embedded record is an
 * {@code @ElementCollection} of the generated embeddable, kept in a table of
 * the owning entity's. The embeddable generator and the database migration
 * must see the same set, or the entity maps a table the migration never
 * creates; resolving it in one place is what keeps them agreeing. A
 * {@code @ValueObject} group has flat members and no collection, so it is
 * skipped.
 * </p>
 *
 * {@snippet :
 *
 * Map<ClassName, Map<String, ElementCollectionDescriptor>> collections
 *     = EmbeddedElementCollections.resolve(metadata, environment, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddedElementCollections {

    private EmbeddedElementCollections() {

        // Not instantiable
    }

    /**
     * Returns the element collections of each generated embeddable, keyed by
     * the embeddable's generated class.
     *
     * @param  metadata    the owning entity
     * @param  environment the host compiler services, used to read each
     *                     embeddable's source
     * @param  extensions  the SPI extension registry
     * @return             the collections per embeddable, omitting those with
     *                     none
     */
    public static Map<ClassName, Map<String, ElementCollectionDescriptor>> resolve(
        final EntityMetadata metadata, final SourceEnvironment environment,
        final EntityGenerationExtensions extensions) {

        final Map<ClassName, Map<String, ElementCollectionDescriptor>> result = new LinkedHashMap<>();

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            final Map<String, ElementCollectionDescriptor> descriptors = collectionsOf(info, environment, extensions);

            if (!descriptors.isEmpty()) {

                result.put(info.generatedClassName(), descriptors);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static Map<String, ElementCollectionDescriptor> collectionsOf(
        final EmbeddableTypeInfo info, final SourceEnvironment environment,
        final EntityGenerationExtensions extensions) {

        if (info.flatFields()) {

            return Map.of();
        }
        final Optional<SourceType> source = environment.findType(info.sourceTypeName().canonicalName());
        return source.map(type -> ElementCollectionResolver.resolve(type, extensions)).orElse(Map.of());
    }
}
