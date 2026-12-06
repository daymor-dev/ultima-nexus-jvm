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
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterizedTypeName;

/**
 * The parts every generated jOOQ adapter declares the same way: its {@code DSLContext}, query-executor and
 * entity-mapper fields.
 *
 * <p>
 * Kept out of the adapter generator, which decides what an entity's adapter does, so that class holds only that
 * decision.
 * </p>
 *
 * {@snippet :
 *
 * builder.addField(JooqAdapterParts.dsl("dsl"));
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqAdapterParts {

    private JooqAdapterParts() {

        // Not instantiable
    }

    /**
     * Declares the injected {@code DSLContext} field.
     *
     * @param  name the field name.
     * @return      the field.
     */
    static FieldSpec dsl(final String name) {

        return FieldSpec.builder(JooqClassNames.DSL_CONTEXT, name, Modifier.PRIVATE, Modifier.FINAL).build();
    }

    /**
     * Declares the query-executor field.
     *
     * @param  name       the field name.
     * @param  entityType the entity type the executor reads.
     * @return            the field.
     */
    static FieldSpec executor(final String name, final ClassName entityType) {

        return FieldSpec
            .builder(ParameterizedTypeName.get(JooqClassNames.JOOQ_QUERY_EXECUTOR, entityType), name, Modifier.PRIVATE,
                Modifier.FINAL)
            .build();
    }

    /**
     * Declares the injected entity-mapper field that bridges the domain model and the entity.
     *
     * @param  name       the field name.
     * @param  mapperType the mapper type.
     * @return            the field.
     */
    static FieldSpec mapper(final String name, final ClassName mapperType) {

        return FieldSpec.builder(mapperType, name, Modifier.PRIVATE, Modifier.FINAL).build();
    }
}
