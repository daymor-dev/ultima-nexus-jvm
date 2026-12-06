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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;

/**
 * Emits the two repository methods a filtered update needs to turn one
 * replacement template into a row per match.
 *
 * <p>
 * {@code rebuildWithIdentity} replaces a row wholesale while keeping its
 * identity; {@code mergeKeepingMissing} lays the template's non-null
 * values over the row. Both keep a {@code @StateMachine} row's own state.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethod(FilteredUpdateMethods.rebuildWithIdentity(metadata));
 * builder.addMethod(FilteredUpdateMethods.mergeKeepingMissing(metadata));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FilteredUpdateMethods {

    /** Replacement-template parameter name shared by the filtered-update override methods. */
    private static final String TEMPLATE_PARAM = "template";

    /** Matched-row parameter name shared by the filtered-update override methods. */
    private static final String ROW_PARAM = "row";

    /** JavaPoet template for a {@code missing=default} per-attribute builder assignment. */
    private static final String KEEP_MISSING_ASSIGNMENT = "merged.$N(template.$N())";

    private FilteredUpdateMethods() {

        // Not instantiable
    }

    /**
     * Returns {@code rebuildWithIdentity}: the template rebuilt with the
     * row's id, version and state.
     *
     * @param  metadata the entity whose repository is generated.
     * @return          the default method.
     */
    public static MethodSpec rebuildWithIdentity(final EntityMetadata metadata) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("rebuildWithIdentity")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(metadata.entityTypeName())
            .addParameter(
                ParameterSpec.builder(metadata.entityTypeName(), TEMPLATE_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(metadata.entityTypeName(), ROW_PARAM).addModifiers(Modifier.FINAL).build());

        final CodeBlock.Builder rebuilt = CodeBlock.builder().add("return template.toBuilder().id(row.getId())");

        if (metadata.versioned()) {

            rebuilt.add(".version(row.getVersion())");
        }

        // The state of a @StateMachine row moves only through its transitions, so a filtered
        // replacement keeps each row's own state rather than the template's.
        if (metadata.hasStateMachine()) {

            final StateMachineDescriptor stateMachine = metadata.stateMachine();
            rebuilt.add(".$N(row.$N())", stateMachine.stateField(), stateMachine.stateGetterName());
        }

        rebuilt.add(keepingInverseCollections(metadata));
        method.addStatement(rebuilt.add(".build()").build());
        return method.build();
    }

    /**
     * Returns the builder calls carrying the row's own collections that the other side maps.
     *
     * <p>
     * Such a collection is not written by this row, so a replacement keeps the row's own: a template carrying
     * none would otherwise replace the row's managed collection with null.
     * </p>
     *
     * @param  metadata the entity whose rows are replaced.
     * @return          the calls, ending where the builder is built, referring to the matched row as {@code row}.
     */
    static String keepingInverseCollections(final EntityMetadata metadata) {

        final StringBuilder calls = new StringBuilder();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (isInverseCollection(property)) {

                calls.append('.')
                    .append(property.fieldName())
                    .append("(row.")
                    .append(GetterNames.toGetterName(property.fieldName(), property.type()))
                    .append("())");
            }
        }
        return calls.toString();
    }

    private static boolean isInverseCollection(final PropertyDescriptor property) {

        return property.isRelationship()
            && property.relationship().type() == RelationshipDescriptor.Type.ONE_TO_MANY
            && !property.relationship().mappedBy().isEmpty();
    }

    /**
     * Returns {@code mergeKeepingMissing}: the row with every non-null
     * template value laid over it, the state field excepted.
     *
     * @param  metadata the entity whose repository is generated.
     * @return          the default method.
     */
    public static MethodSpec mergeKeepingMissing(final EntityMetadata metadata) {

        final ClassName entityType = metadata.entityTypeName();
        final ClassName builderType = entityType.nestedClass("Builder");
        final MethodSpec.Builder method = MethodSpec.methodBuilder("mergeKeepingMissing")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(entityType)
            .addParameter(ParameterSpec.builder(entityType, TEMPLATE_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(entityType, ROW_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T merged = row.toBuilder()", builderType);

        for (final PropertyDescriptor property: mergeableProperties(metadata)) {

            if (!metadata.stateMachine().isStateField(property.fieldName())) {

                addKeepMissingAssignment(method, property);
            }
        }
        method.addStatement("return merged.build()");
        return method.build();
    }

    private static List<PropertyDescriptor> mergeableProperties(final EntityMetadata metadata) {

        if (!metadata.hasParentEntity() || metadata.parentProperties().isEmpty()) {

            return metadata.properties();
        }
        final List<PropertyDescriptor> all = new ArrayList<>(metadata.parentProperties());
        all.addAll(metadata.properties());
        return all;
    }

    private static void addKeepMissingAssignment(final MethodSpec.Builder method, final PropertyDescriptor property) {

        final String field = property.fieldName();
        final String getter = GetterNames.toGetterName(field, property.type());

        if (property.type().isPrimitive()) {

            method.addStatement(KEEP_MISSING_ASSIGNMENT, field, getter);
            return;
        }
        method.beginControlFlow("if (template.$N() != null)", getter)
            .addStatement(KEEP_MISSING_ASSIGNMENT, field, getter)
            .endControlFlow();
    }
}
