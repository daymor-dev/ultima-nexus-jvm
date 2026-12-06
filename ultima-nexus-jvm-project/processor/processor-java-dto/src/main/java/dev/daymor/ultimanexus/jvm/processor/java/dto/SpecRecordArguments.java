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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Builds the argument list a generated model hands to the spec record it
 * mirrors.
 *
 * <p>
 * A model holds a related plain record as that record's model, so each such
 * value is converted back through its own {@code toRecord()} — element by
 * element for a collection — before the spec record is constructed. The model's
 * constructor and its {@code toRecord()} both build the record this way, so
 * the record's own compact-constructor checks run on the values the model
 * holds.
 * </p>
 *
 * {@snippet :
 * CodeBlock arguments = SpecRecordArguments.of("id", nonIdProperties);
 * // id, title, shelf == null ? null : shelf.toRecord(), genres == null ? null : genres.stream()...
 * method.addStatement("return new $T($L)", sourceTypeName, arguments);
 * }
 *
 * @author Malcolm Rozé
 * @see    DomainReferences#heldAsRelatedModel(PropertyDescriptor)
 * @since  0.9.0
 */
final class SpecRecordArguments {

    private SpecRecordArguments() {

        // Not instantiable
    }

    /**
     * Returns the spec record's constructor arguments, in declaration order.
     *
     * @param  idField         the model's id field, the record's first
     *                         component.
     * @param  nonIdProperties the modelled non-id properties.
     * @return                 the argument list.
     */
    static CodeBlock of(final String idField, final List<PropertyDescriptor> nonIdProperties) {

        final CodeBlock.Builder arguments = CodeBlock.builder().add("$N", idField);

        for (final PropertyDescriptor property: nonIdProperties) {

            if (DomainReferences.heldAsRelatedModel(property)) {

                arguments.add(", $L", recordValue(property));
            } else {

                arguments.add(", $N", property.fieldName());
            }
        }
        return arguments.build();
    }

    private static CodeBlock recordValue(final PropertyDescriptor property) {

        final String field = property.fieldName();

        if (!property.relationship().isCollection()) {

            return CodeBlock.of("$N == null ? null : $N.toRecord()", field, field);
        }
        final ClassName related = property.relationship().targetModelType();

        if (isListLike(property.type())) {

            return CodeBlock.of("$N == null ? null : $N.stream().map($T::toRecord).toList()", field, field, related);
        }
        return CodeBlock.of("$N == null ? null : $N.stream().map($T::toRecord).collect($T.toCollection($T::new))",
            field, field, related, Collectors.class, LinkedHashSet.class);
    }

    private static boolean isListLike(final TypeName collectionType) {

        return collectionType instanceof final ParameterizedTypeName parameterized
            && (parameterized.rawType.equals(ClassName.get(List.class))
                || parameterized.rawType.equals(ClassName.get(Collection.class)));
    }
}
