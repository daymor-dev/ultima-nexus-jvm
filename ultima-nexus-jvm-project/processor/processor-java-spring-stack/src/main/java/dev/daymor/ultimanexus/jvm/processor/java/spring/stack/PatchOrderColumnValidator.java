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

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Compile-time validator that warns when an entity exposes a
 * {@code List<>}-shaped {@code @ElementCollection} field that is
 * patched via JSON Patch / Merge Patch but lacks the
 * {@code @OrderColumn} annotation.
 *
 * <p>
 * Without {@code @OrderColumn}, Hibernate does not preserve list
 * ordering across save / load cycles — the elements come back in
 * the order the database returns them, which is implementation-
 * defined. Indexed JSON Patch operations
 * ({@code add /tags/2}, {@code replace /tags/0}, etc.) become
 * non-deterministic against such fields. The warning surfaces the
 * issue at compile time so users can either add the annotation or
 * acknowledge the limitation.
 * </p>
 *
 * <p>
 * The check fires only when the entity's {@code @Patch.allowed}
 * set contains {@link PatchStrategy#JSON_PATCH} or
 * {@link PatchStrategy#MERGE_PATCH} — the strategies that route
 * list-mutating wire formats through the generated
 * {@link JsonPatchElementCollectionCases} dispatch.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PatchOrderColumnValidator {

    private PatchOrderColumnValidator() {

        // Not instantiable
    }

    /**
     * Emits an advisory note
     * for every {@code List<>}-shaped property that lacks
     * {@code @OrderColumn} but participates in indexed PATCH
     * operations.
     *
     * @param patch       the resolved patch metadata.
     * @param properties  the entity's applicable properties.
     * @param origin      the source element used as the diagnostic
     *                    anchor.
     * @param environment the environment the note is reported through.
     */
    static void validate(
        final PatchInfo patch, final List<PropertyDescriptor> properties, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!routesIndexedPatchOps(patch)) {

            return;
        }

        for (final PropertyDescriptor property: properties) {

            if (property.isRelationship()) {

                continue;
            }

            if (!isListShaped(property)) {

                continue;
            }

            if (hasAnnotation(property, SpringClassNames.ELEMENT_COLLECTION)
                && !hasAnnotation(property, SpringClassNames.ORDER_COLUMN)) {

                environment.note(missingOrderColumnMessage(property), origin);
            }
        }
    }

    private static boolean routesIndexedPatchOps(final PatchInfo patch) {

        return patch.allowed().contains(PatchStrategy.JSON_PATCH)
            || patch.allowed().contains(PatchStrategy.MERGE_PATCH);
    }

    private static boolean isListShaped(final PropertyDescriptor property) {

        return property.type() instanceof final ParameterizedTypeName parameterized
            && parameterized.rawType.equals(SpringClassNames.LIST);
    }

    private static boolean hasAnnotation(final PropertyDescriptor property, final ClassName annotation) {

        for (final AnnotationSpec spec: property.annotations()) {

            if (spec.type instanceof final ClassName className && className.equals(annotation)) {

                return true;
            }
        }
        return false;
    }

    private static String missingOrderColumnMessage(final PropertyDescriptor property) {

        return "@ElementCollection List<> field '"
            + property.fieldName()
            + "' lacks @OrderColumn — indexed JSON Patch / Merge Patch operations on this field will be "
            + "non-deterministic because Hibernate does not preserve list order without @OrderColumn. Either add "
            + "@OrderColumn or accept that '/"
            + property.fieldName()
            + "/N' index ordering is implementation-defined.";
    }
}
