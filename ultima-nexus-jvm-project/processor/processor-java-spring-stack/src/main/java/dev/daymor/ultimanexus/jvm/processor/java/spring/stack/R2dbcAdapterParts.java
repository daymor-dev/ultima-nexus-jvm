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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * The parts every generated reactive R2DBC adapter declares the same way: its template and query-executor fields
 * and its {@code @Generated} mark.
 *
 * <p>
 * Kept out of the adapter generator, which decides what an entity's adapter does, so that class holds only that
 * decision.
 * </p>
 *
 * {@snippet :
 *
 * builder.addField(R2dbcAdapterParts.template("template"));
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class R2dbcAdapterParts {

    private R2dbcAdapterParts() {

        // Not instantiable
    }

    /**
     * Declares the entity-operations field: the injected template, confined to the tenant when the entity is
     * tenant-scoped.
     *
     * @param  name the field name.
     * @return      the field.
     */
    static FieldSpec template(final String name) {

        return FieldSpec.builder(R2dbcClassNames.R2DBC_ENTITY_OPERATIONS, name, Modifier.PRIVATE, Modifier.FINAL)
            .build();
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
            .builder(ParameterizedTypeName.get(R2dbcClassNames.R2DBC_QUERY_EXECUTOR, entityType), name,
                Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    /**
     * The {@code @Generated} mark naming the processor.
     *
     * @param  processorName the canonical processor name.
     * @return               the annotation.
     */
    static AnnotationSpec generated(final String processorName) {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build();
    }
}
