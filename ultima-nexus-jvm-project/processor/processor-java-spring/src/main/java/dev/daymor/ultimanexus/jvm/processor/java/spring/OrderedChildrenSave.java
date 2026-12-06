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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

/**
 * Renders how the use case stores the children of a parent created together with
 * them.
 *
 * <p>
 * Children are stored one by one through the child's service. When the parent
 * orders its children ({@code orderBy}), each child is stored with its index in
 * the request, from {@code 0}, whatever the request names for that property, so
 * the order sent is the order read back.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock loop = new OrderedChildrenSave(childMeta, toParent).statements(childModel, "bookService");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OrderedChildrenSave {

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /** The child's to-one relationship to the parent. */
    private final RelationshipDescriptor toParent;

    /**
     * Creates the renderer.
     *
     * @param childMeta the child entity metadata.
     * @param toParent  the child's to-one relationship to the parent.
     */
    OrderedChildrenSave(final EntityMetadata childMeta, final RelationshipDescriptor toParent) {

        this.childMeta = childMeta;
        this.toParent = toParent;
    }

    /**
     * Returns the statements storing every child into {@code storedChildren}.
     *
     * @param  childModel the child's domain type.
     * @param  childField the field holding the child's service.
     * @return            the statements.
     */
    CodeBlock statements(final ClassName childModel, final String childField) {

        final String orderBy = toParent.inverseReads().orderBy();
        final CodeBlock.Builder block = CodeBlock.builder();

        if (orderBy.isEmpty()) {

            return block.beginControlFlow("for (final $T child: children)", childModel)
                .addStatement("storedChildren.add($N.save(child.toBuilder().$N(parentRef).build()))", childField,
                    toParent.inverseFieldName())
                .endControlFlow()
                .build();
        }
        return block.beginControlFlow("for (int index = 0; index < children.size(); index++)")
            .addStatement("storedChildren.add($N.save(children.get(index).toBuilder().$N($L).$N(parentRef).build()))",
                childField, orderBy, indexExpression(orderBy), toParent.inverseFieldName())
            .endControlFlow()
            .build();
    }

    private String indexExpression(final String orderBy) {

        final TypeName type = childMeta.properties()
            .stream()
            .filter(property -> property.fieldName().equals(orderBy))
            .findFirst()
            .map(PropertyDescriptor::type)
            .orElseThrow(() -> new IllegalArgumentException("The child has no property " + orderBy + " to order by"));

        if (TypeName.LONG.equals(type.unbox())) {

            return "(long) index";
        }
        return "index";
    }
}
