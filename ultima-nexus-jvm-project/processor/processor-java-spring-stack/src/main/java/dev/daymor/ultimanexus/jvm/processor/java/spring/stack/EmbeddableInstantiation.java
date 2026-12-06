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

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Shape-aware emission helpers shared by the embeddable JSON Patch
 * walkers and deep-merge cases.
 *
 * <p>
 * A framework-generated embeddable wrapper is a bean-style class
 * with a no-arg constructor and {@code getX()} accessors, while a
 * {@link EmbeddableTypeInfo#directlyEmbedded() directly-embedded}
 * user record exposes only its canonical all-args constructor and
 * bare component accessors. This helper picks the right form for
 * both so the generated patch code compiles against either shape.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchEmbeddableCases
 * @see    JsonPatchEmbeddableWalkers
 * @since  0.9.0
 */
final class EmbeddableInstantiation {

    private EmbeddableInstantiation() {

        // Not instantiable
    }

    /**
     * Returns the read-accessor method name for a field of the
     * embeddable, honouring its
     * {@link EmbeddableTypeInfo#accessorShape() accessor shape}.
     *
     * @param  embeddable the embeddable owning the field.
     * @param  property   the field whose accessor is needed.
     * @return            {@code getX()} for a bean wrapper,
     *                    {@code x()} for a record.
     */
    static String accessorName(final EmbeddableTypeInfo embeddable, final PropertyDescriptor property) {

        return GetterNames.toAccessorName(property.fieldName(), property.type(), embeddable.accessorShape());
    }

    /**
     * Returns a {@link CodeBlock} constructing a blank instance of
     * the embeddable — {@code new Wrapper()} for a bean wrapper (no-
     * arg constructor), {@code new Record(null, ..., null)} for a
     * directly-embedded record (canonical all-args constructor with
     * every component {@code null}).
     *
     * @param  embeddable the embeddable to instantiate.
     * @return            the constructor invocation code block.
     */
    static CodeBlock blankInstance(final EmbeddableTypeInfo embeddable) {

        if (embeddable.accessorShape() != GetterNames.OwnerShape.RECORD) {

            return CodeBlock.of("new $T()", embeddable.generatedClassName());
        }
        final CodeBlock.Builder args = CodeBlock.builder();
        boolean first = true;

        for (final PropertyDescriptor property: embeddable.properties()) {

            if (!first) {

                args.add(", ");
            }
            args.add("$L", defaultLiteral(property.type()));
            first = false;
        }
        return CodeBlock.of("new $T($L)", embeddable.generatedClassName(), args.build());
    }

    private static String defaultLiteral(final TypeName type) {

        if (!type.isPrimitive()) {

            return "null";
        }

        if (type.equals(TypeName.BOOLEAN)) {

            return "false";
        }
        return "0";
    }
}
