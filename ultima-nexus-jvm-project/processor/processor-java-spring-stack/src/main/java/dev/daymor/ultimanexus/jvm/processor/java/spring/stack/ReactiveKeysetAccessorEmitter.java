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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Emits the reactive service's {@code keysetOf} accessor — the per-property
 * read a cursor's boundary values are built from.
 *
 * <p>
 * A keyset cursor encodes the sort values of the row it points at, so
 * resuming after it means comparing those values against the same columns
 * the query orders by. Reading the wrong value produces a boundary the
 * database cannot match: rows are silently skipped or repeated, and which
 * ones varies per request.
 * </p>
 *
 * <p>
 * The base interface declares a default that returns the row's id for every
 * property, which is correct only when the sort is on the id itself. Without
 * this override a cursor sorted on any other column carries the id under
 * that column's name, so every generated reactive service needs the switch
 * emitted here — the default is a fallback, never the intended behaviour.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveKeysetAccessorEmitter.append(builder, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceClassGenerator
 * @since  0.9.0
 */
final class ReactiveKeysetAccessorEmitter {

    /** The accessor the reactive cursor support reads each sort value through. */
    private static final String METHOD = "keysetOf";

    /** The generated method's model parameter name. */
    private static final String MODEL = "model";

    /** The generated method's property parameter name. */
    private static final String PROPERTY = "property";

    /** The id property, which is every cursor's trailing tiebreaker. */
    private static final String ID_PROPERTY = "id";

    private ReactiveKeysetAccessorEmitter() {

        // Not instantiable
    }

    /**
     * Appends the {@code keysetOf} override to the generated service.
     *
     * @param builder  the service type builder.
     * @param metadata the entity metadata supplying the readable
     *                 properties.
     */
    static void append(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        final ClassName entityType = metadata.entityTypeName();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ClassName.get(Object.class))
            .addParameter(entityType, MODEL, Modifier.FINAL)
            .addParameter(ClassName.get(String.class), PROPERTY, Modifier.FINAL)
            .beginControlFlow("return switch ($N)", PROPERTY);

        for (final PropertyDescriptor property: sortableProperties(metadata)) {

            method.addStatement("case $S -> $N.$L()", property.fieldName(), MODEL, accessorOf(property));
        }
        builder.addMethod(method.addStatement("default -> $N.getId()", MODEL).endControlFlow("").build());
    }

    /**
     * Returns the properties a cursor may be ordered by.
     *
     * <p>
     * Relationships, embeddables and collections are excluded: a keyset
     * boundary has to be a single comparable column, which those are not.
     * The id is excluded because the base method's default already returns
     * it, and it is the trailing tiebreaker on every cursor regardless of
     * the requested sort.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @return          the sortable scalar properties.
     */
    private static Iterable<PropertyDescriptor> sortableProperties(final EntityMetadata metadata) {

        return metadata.properties()
            .stream()
            .filter(property -> property.relationship() == null)
            .filter(property -> !property.isEmbeddable() && !property.isAutoEmbeddable())
            .filter(property -> !ID_PROPERTY.equals(property.fieldName()))
            .toList();
    }

    private static String accessorOf(final PropertyDescriptor property) {

        return GetterNames.toAccessorName(property.fieldName(), property.type(), GetterNames.OwnerShape.BEAN);
    }
}
