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

import java.util.Locale;

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * How a property of a jOOQ-persisted entity is named and read on the generated {@code Tables} class: its column, the
 * member that exposes the column, the getter that supplies its value, and the value as the column stores it.
 *
 * <p>
 * Kept apart from the adapter generator, which decides what statements an entity's adapter issues, so that class
 * holds only that decision.
 * </p>
 *
 * {@snippet :
 *
 * String member = JooqColumns.member(JooqColumns.column(property));
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqColumns {

    private JooqColumns() {

        // Not instantiable
    }

    /**
     * The snake-case column a scalar property is stored in.
     *
     * @param  property the property.
     * @return          the column name.
     */
    static String column(final PropertyDescriptor property) {

        return NamingConventions.toSnakeCase(property.fieldName());
    }

    /**
     * The member of a generated table exposing the column.
     *
     * @param  column the column name.
     * @return        the uppercase member name.
     */
    static String member(final String column) {

        return column.toUpperCase(Locale.ROOT);
    }

    /**
     * The name of the getter supplying the property's value.
     *
     * @param  property the property.
     * @return          the getter name.
     */
    static String getter(final PropertyDescriptor property) {

        return GetterNames.toGetterName(property.fieldName(), property.type());
    }

    /**
     * The expression reading the property's value off a source, as the column stores it: an enum by name.
     *
     * @param  property the property.
     * @param  source   the local holding the entity or model.
     * @return          the value expression.
     */
    static CodeBlock value(final PropertyDescriptor property, final String source) {

        if (property.isEnum()) {

            return CodeBlock.of("$N.$L() == null ? null : $N.$L().name()", source, getter(property), source,
                getter(property));
        }
        return CodeBlock.of("$N.$L()", source, getter(property));
    }
}
