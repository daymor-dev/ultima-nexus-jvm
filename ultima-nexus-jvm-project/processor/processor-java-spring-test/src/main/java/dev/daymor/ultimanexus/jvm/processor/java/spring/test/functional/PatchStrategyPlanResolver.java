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

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Resolves the {@link PatchStrategyPlan} for an entity — the enum
 * field with a coercible constant, the embeddable field with a scalar
 * {@code String} sub-field, and the ordered {@code List<String>} /
 * unordered {@code Set<String>} element-collection fields the
 * PATCH-strategy suite targets.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PatchStrategyPlanResolver {

    /** The {@code java.lang.String} type name — sub-field eligibility check. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** The {@code java.util} package — collection raw-type package. */
    private static final String JAVA_UTIL = "java.util";

    /** The {@code java.util.List} raw type — ordered collection check. */
    private static final ClassName LIST_TYPE = ClassName.get(JAVA_UTIL, "List");

    /** The {@code java.util.Set} raw type — unordered collection check. */
    private static final ClassName SET_TYPE = ClassName.get(JAVA_UTIL, "Set");

    /** Sample value the embeddable sub-path test writes. */
    private static final String EMBEDDABLE_SAMPLE = "Patched sub value";

    private PatchStrategyPlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the plan, leaving each field shape {@code null} when
     * the entity carries no such field.
     *
     * @param  metadata    the entity metadata
     * @param  environment the source environment (for enum constants)
     * @return             the resolved plan
     */
    static PatchStrategyPlan resolve(final EntityMetadata metadata, final SourceEnvironment environment) {

        final String[] enumPair = resolveEnum(metadata, environment);
        final String[] embeddablePair = EmbeddableSubFieldResolver.resolveScalarSub(metadata, environment);
        return new PatchStrategyPlan(enumPair[0], enumPair[1], embeddablePair[0], embeddablePair[1], EMBEDDABLE_SAMPLE,
            resolveStringCollectionField(metadata, LIST_TYPE), resolveStringCollectionField(metadata, SET_TYPE),
            resolveCollectionRelationshipField(metadata),
            EmbeddableSubFieldResolver.resolveNestedList(metadata, environment));
    }

    private static @Nullable String resolveCollectionRelationshipField(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()
                && property.relationship() != null
                && property.relationship().isCollection()) {

                return property.fieldName();
            }
        }
        return null;
    }

    private static @Nullable String resolveStringCollectionField(final EntityMetadata metadata, final ClassName raw) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()
                && property.type() instanceof final ParameterizedTypeName parameterized
                && parameterized.rawType.equals(raw)
                && parameterized.typeArguments.size() == 1
                && STRING_TYPE.equals(parameterized.typeArguments.get(0))) {

                return property.fieldName();
            }
        }
        return null;
    }

    private static String[] resolveEnum(final EntityMetadata metadata, final SourceEnvironment environment) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isEnum() && property.type() instanceof final ClassName enumType) {

                final List<String> constants = EnumConstantLookup.of(enumType, environment);

                if (!constants.isEmpty()) {

                    return new String[] {
                        property.fieldName(), constants.get(0)
                    };
                }
            }
        }
        return new String[] {
            null, ""
        };
    }
}
