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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Holds the metadata needed to generate — or, for a directly
 * embedded {@code @Embeddable} type, to reference — the
 * {@code @Embeddable} companion of an auto-detected,
 * {@code @ValueObject}-grouped, or directly-embedded value object
 * property.
 *
 * <p>
 * Instances are collected during property extraction (where the
 * annotation processor has access to the source
 * {@code TypeElement}) and passed through
 * {@link EntityMetadata} to the code generators.
 * </p>
 *
 * <p>
 * When {@link #generatedClassName()} equals
 * {@link #sourceTypeName()} the embeddable is the user's own
 * {@code @Embeddable} type embedded directly (no wrapper is
 * generated); {@link #accessorShape()} then reflects whether that
 * type is a record (bare component accessors, canonical all-args
 * constructor only) or a bean-style class. Generated wrappers are
 * always bean-shaped.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddableTypeInfo info = new EmbeddableTypeInfo(ClassName.get("com.example", "AddressEmbeddable"),
 *     ClassName.get("com.example", "Address"), properties, List.of(), false, List.of(), "address",
 *     GetterNames.OwnerShape.BEAN);
 * }
 *
 * @param  generatedClassName the class name of the embeddable to
 *                            generate (e.g., {@code AddressEmbeddable}),
 *                            or the source type itself when embedded
 *                            directly
 * @param  sourceTypeName     the original source type name
 *                            (e.g., {@code Address})
 * @param  properties         the properties to include in the
 *                            generated embeddable
 * @param  classAnnotations   extra annotations for the generated
 *                            class (from {@code @ValueObject})
 * @param  flatFields         {@code true} when the source record
 *                            has flat fields grouped by
 *                            {@code @ValueObject}, {@code false}
 *                            when the source has a nested object
 *                            (auto-detection mode)
 * @param  sourceFieldNames   the original flat field names on the
 *                            source record (populated only for
 *                            {@code @ValueObject} groups; empty
 *                            for auto-detected embeddables)
 * @param  embeddedFieldName  the field name on the entity for the
 *                            {@code @Embedded} property
 * @param  accessorShape      whether code that reads fields off an
 *                            instance must use record component
 *                            accessors or bean getters — always
 *                            {@link GetterNames.OwnerShape#BEAN} for
 *                            generated wrappers
 * @author                    Malcolm Rozé
 * @since                     0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record EmbeddableTypeInfo(
    ClassName generatedClassName, ClassName sourceTypeName, List<PropertyDescriptor> properties,
    List<AnnotationSpec> classAnnotations, boolean flatFields, List<String> sourceFieldNames, String embeddedFieldName,
    GetterNames.OwnerShape accessorShape) {

    /**
     * Creates an embeddable type info with defensive copies.
     *
     * @param generatedClassName the generated class name
     * @param sourceTypeName     the source type name
     * @param properties         the properties
     * @param classAnnotations   the class annotations
     * @param flatFields         the flat fields flag
     * @param sourceFieldNames   the source field names
     * @param embeddedFieldName  the embedded field name
     * @param accessorShape      the instance accessor shape
     */
    public EmbeddableTypeInfo {

        properties = List.copyOf(properties);
        classAnnotations = List.copyOf(classAnnotations);
        sourceFieldNames = List.copyOf(sourceFieldNames);
    }

    /**
     * {@return {@code true} when this embeddable is the user's own
     * {@code @Embeddable} type embedded directly, so no wrapper
     * class should be generated for it}
     *
     * <p>
     * Distinguished from a {@code @ValueObject} group — which also
     * reuses the source class name but is {@link #flatFields()
     * flat-field}-based and still generates a wrapper — by the
     * absence of flat fields.
     * </p>
     */
    public boolean directlyEmbedded() {

        return generatedClassName.equals(sourceTypeName) && !flatFields;
    }
}
