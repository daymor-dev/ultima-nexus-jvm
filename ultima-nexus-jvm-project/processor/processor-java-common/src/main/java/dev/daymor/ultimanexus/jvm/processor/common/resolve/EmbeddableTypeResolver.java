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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves every embeddable type an entity's properties contribute.
 *
 * <p>
 * Three sources feed the same list and must not diverge: the value objects the
 * caller already resolved, the auto-embeddables inferred from property shape,
 * and the types a property embeds directly. Keeping them in one place is what
 * stops a property from being embedded twice, or from being embedded with the
 * wrong accessor shape — and what lets the generated tests build an entity's
 * embedded values exactly as the generated entity declares them.
 * </p>
 *
 * {@snippet :
 *
 * List<EmbeddableTypeInfo> embeddables
 *     = EmbeddableTypeResolver.resolveAll(properties, packageName, valueObjects, excluded, environment, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @see    EmbeddableTypeInfo
 * @since  0.9.0
 */
public final class EmbeddableTypeResolver {

    private EmbeddableTypeResolver() {

        // Not instantiable
    }

    /**
     * Resolves the value-object, auto-detected, and directly embedded types
     * into one list.
     *
     * @param  properties       the entity's resolved properties
     * @param  resolvedPackage  the package generated embeddables land in
     * @param  valueObjectTypes the value objects the caller already resolved
     * @param  excludedPackages annotation package prefixes not propagated
     * @param  environment      the host compiler services
     * @param  extensions       the SPI extension registry
     * @return                  every embeddable the entity contributes
     */
    public static List<EmbeddableTypeInfo> resolveAll(
        final List<PropertyDescriptor> properties, final String resolvedPackage,
        final List<EmbeddableTypeInfo> valueObjectTypes, final Set<String> excludedPackages,
        final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        final List<EmbeddableTypeInfo> all = new ArrayList<>(valueObjectTypes);
        all.addAll(SourceAttributeReader.resolveAutoEmbeddables(properties, resolvedPackage, excludedPackages,
            environment, extensions));
        all.addAll(resolveDirectlyEmbedded(properties, excludedPackages, environment, extensions));
        return all;
    }

    private static List<EmbeddableTypeInfo> resolveDirectlyEmbedded(
        final List<PropertyDescriptor> properties, final Set<String> excludedPackages,
        final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        final List<EmbeddableTypeInfo> result = new ArrayList<>();
        final Set<String> seen = new HashSet<>();

        for (final PropertyDescriptor property: properties) {

            if (!property.isEmbeddable()
                || property.isAutoEmbeddable()
                || !(property.type() instanceof final ClassName sourceClassName)
                || !seen.add(sourceClassName.canonicalName())) {

                continue;
            }
            final SourceType embeddableSource = environment.findType(sourceClassName.canonicalName()).orElse(null);

            if (embeddableSource == null) {

                continue;
            }
            final List<PropertyDescriptor> embeddableProps
                = SourcePropertyReader.read(embeddableSource, "", Set.of(), excludedPackages, extensions);

            result.add(new EmbeddableTypeInfo(sourceClassName, sourceClassName, embeddableProps, List.of(), false,
                List.of(), property.fieldName(), accessorShapeOf(SourceKind.resolve(embeddableSource))));
        }
        return result;
    }

    private static GetterNames.OwnerShape accessorShapeOf(final SourceKind sourceKind) {

        if (sourceKind == SourceKind.RECORD) {

            return GetterNames.OwnerShape.RECORD;
        }
        return GetterNames.OwnerShape.BEAN;
    }
}
