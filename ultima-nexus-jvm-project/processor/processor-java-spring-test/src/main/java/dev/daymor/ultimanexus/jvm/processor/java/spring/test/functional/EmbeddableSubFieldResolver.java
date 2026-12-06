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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Optional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves embeddable-targeting PATCH-strategy plan fields by
 * introspecting an {@code @Embeddable} record's components — the scalar
 * {@code String} sub-field the whole-embeddable suite anchors on, and
 * the nested {@code List<String>} {@code @ElementCollection} sub-field
 * the nested-collection suite targets.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EmbeddableSubFieldResolver {

    /** The {@code java.lang.String} type name — sub-field eligibility check. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** The {@code java.util.List} raw type — nested element-collection check. */
    private static final ClassName LIST_TYPE = ClassName.get("java.util", "List");

    private EmbeddableSubFieldResolver() {

        // Not instantiable
    }

    /**
     * Resolves the first embeddable field plus its first scalar
     * {@code String} sub-field, or {@code null}-bearing pair when none.
     *
     * @param  metadata    the entity metadata
     * @param  environment the source environment
     * @return             {@code [fieldName, subFieldName]}, or
     *                     {@code [null, ""]} when none applies
     */
    static String[] resolveScalarSub(final EntityMetadata metadata, final SourceEnvironment environment) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (isEmbeddable(property) && property.type() instanceof final ClassName embeddableType) {

                final String sub = firstStringSubField(embeddableType, environment);

                if (sub != null) {

                    return new String[] {
                        property.fieldName(), sub
                    };
                }
            }
        }
        return new String[] {
            null, ""
        };
    }

    /**
     * Resolves the first embeddable field plus its nested
     * {@code List<String>} element-collection sub-field, or
     * {@code null} when none.
     *
     * @param  metadata    the entity metadata
     * @param  environment the source environment
     * @return             the resolved target, or {@code null}
     */
    static PatchStrategyPlan.@Nullable NestedCollectionTarget resolveNestedList(
        final EntityMetadata metadata, final SourceEnvironment environment) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (isEmbeddable(property) && property.type() instanceof final ClassName embeddableType) {

                final String listSub = firstStringListSubField(embeddableType, environment);

                if (listSub != null) {

                    return new PatchStrategyPlan.NestedCollectionTarget(property.fieldName(), listSub);
                }
            }
        }
        return null;
    }

    private static boolean isEmbeddable(final PropertyDescriptor property) {

        return property.isEmbeddable() || property.isAutoEmbeddable();
    }

    private static @Nullable
        String firstStringSubField(final ClassName embeddableType, final SourceEnvironment environment) {

        final Optional<SourceType> declaration = environment.findType(embeddableType.canonicalName());

        if (declaration.isEmpty()) {

            return null;
        }

        for (final SourceProperty property: declaration.get().properties()) {

            if (STRING_TYPE.equals(property.type().typeName())) {

                return property.simpleName();
            }
        }
        return null;
    }

    private static @Nullable
        String firstStringListSubField(final ClassName embeddableType, final SourceEnvironment environment) {

        final Optional<SourceType> declaration = environment.findType(embeddableType.canonicalName());

        if (declaration.isEmpty()) {

            return null;
        }

        for (final SourceProperty property: declaration.get().properties()) {

            if (property.type().typeName() instanceof final ParameterizedTypeName parameterized
                && parameterized.rawType.equals(LIST_TYPE)
                && parameterized.typeArguments.size() == 1
                && STRING_TYPE.equals(parameterized.typeArguments.get(0))) {

                return property.simpleName();
            }
        }
        return null;
    }
}
