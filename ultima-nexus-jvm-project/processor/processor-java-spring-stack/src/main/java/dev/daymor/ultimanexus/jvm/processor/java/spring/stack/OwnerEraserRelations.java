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
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Reads, from an owned entity's relationships, what its eraser needs to know about
 * other rows: which rows go with it and which owned entities must be erased after it.
 *
 * {@snippet :
 *
 * CodeBlock dependents = OwnerEraserRelations.dependents(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnerEraserGenerator
 * @since  0.9.0
 */
final class OwnerEraserRelations {

    /** The R2DBC erasure helper's dependent-row descriptor. */
    private static final ClassName R2DBC_DEPENDENT
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.r2dbc", "R2dbcOwnerErasure", "Dependent");

    /** {@code java.util.Set}. */
    private static final ClassName SET = ClassName.get(Set.class);

    /** {@code java.util.List}. */
    private static final ClassName LIST = ClassName.get(List.class);

    /** The cascade operations that make a collection's rows go with their parent. */
    private static final Set<String> REMOVING_CASCADES = Set.of("REMOVE", "ALL");

    private OwnerEraserRelations() {

        // Not instantiable
    }

    /**
     * The {@code List.of(...)} of rows an R2DBC erasure deletes before the owned ones.
     *
     * @param  metadata the owned entity.
     * @return          the list expression, empty when nothing depends on the owned rows.
     */
    static CodeBlock dependents(final EntityMetadata metadata) {

        final List<CodeBlock> dependents = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null && cascadesRemoval(relationship)) {

                dependents.add(CodeBlock.of("new $T($T.class, $S)", R2DBC_DEPENDENT, relationship.targetEntityType(),
                    NamingConventions.toSnakeCase(relationship.mappedBy()) + "_id"));
            }
        }

        if (dependents.isEmpty()) {

            return CodeBlock.of("$T.of()", LIST);
        }

        return CodeBlock.of("$T.of($L)", LIST, CodeBlock.join(dependents, ", "));
    }

    // Only a collection the child owns through a foreign key it names (mappedBy) can be deleted by that key,
    // and only one declared to go with its parent is the owner's data rather than something merely related.
    private static boolean cascadesRemoval(final RelationshipDescriptor relationship) {

        if (!relationship.isCollection() || relationship.mappedBy().isEmpty()) {

            return false;
        }

        return relationship.orphanRemoval()
            || relationship.cascade().stream().anyMatch(op -> REMOVING_CASCADES.contains(op.toUpperCase(Locale.ROOT)));
    }

    /**
     * The properties pointing at the entity's own type, which the eraser must detach before it
     * deletes rows that reference each other.
     *
     * @param  metadata the owned entity.
     * @return          the property names, in a stable order; empty when the entity references only other types.
     */
    static List<String> selfReferences(final EntityMetadata metadata) {

        final Set<String> names = new TreeSet<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null && relationship.isToOne() && isSelf(metadata, relationship)) {

                names.add(property.fieldName());
            }
        }
        return List.copyOf(names);
    }

    /**
     * The trailing arguments of an eraser call naming the self-referencing properties.
     *
     * @param  metadata the owned entity.
     * @return          {@code , "a", "b"} or an empty block when the entity has none.
     */
    static CodeBlock selfReferenceArguments(final EntityMetadata metadata) {

        final CodeBlock.Builder arguments = CodeBlock.builder();

        for (final String name: selfReferences(metadata)) {

            arguments.add(", $S", name);
        }
        return arguments.build();
    }

    private static boolean isSelf(final EntityMetadata metadata, final RelationshipDescriptor relationship) {

        return metadata.entitySimpleName().equals(relationship.targetAccess().entityName());
    }

    /**
     * The {@code Set.of(...)} of owned entities this one must be erased before.
     *
     * @param  metadata the owned entity.
     * @return          the {@code precedes} method.
     */
    // An owned entity pointing at another owned entity must lose its rows first, or the foreign key refuses
    // the second erasure; the pointed-at entity is the one this one precedes.
    static MethodSpec precedes(final EntityMetadata metadata) {

        final Set<String> targets = new TreeSet<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null
                && !relationship.isCollection()
                && relationship.targetAccess().owned()
                && !isSelf(metadata, relationship)) {

                targets.add(relationship.targetAccess().entityName());
            }
        }
        final MethodSpec.Builder method = MethodSpec.methodBuilder("precedes")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SET, ClassName.get(String.class)));

        if (targets.isEmpty()) {

            return method.addStatement("return $T.of()", SET).build();
        }
        final List<CodeBlock> names = targets.stream().map(name -> CodeBlock.of("$S", name)).toList();

        return method.addStatement("return $T.of($L)", SET, CodeBlock.join(names, ", ")).build();
    }
}
