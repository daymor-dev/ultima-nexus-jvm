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

import com.squareup.javapoet.ClassName;

/**
 * Centralises the jOOQ and jOOQ-runtime {@link ClassName} constants the
 * {@link JooqOutputAdapterGenerator} emits into generated source.
 *
 * <p>
 * Following the framework's import rule for code generators, every
 * {@code (package, simple-name)} pair the jOOQ adapter emits lives here
 * as a named constant rather than an inline string, so the generated
 * source stays free of fully-qualified type names and the dependency on
 * jOOQ is visible to tooling.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec dsl = FieldSpec.builder(JooqClassNames.DSL_CONTEXT, "dsl").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqClassNames {

    /** The jOOQ {@code org.jooq} package. */
    private static final String JOOQ_PACKAGE = "org.jooq";

    /** The framework's jOOQ-runtime support package. */
    private static final String JOOQ_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.jooq";

    /** The jOOQ {@code DSLContext} entry point. */
    static final ClassName DSL_CONTEXT = ClassName.get(JOOQ_PACKAGE, "DSLContext");

    /** The jOOQ {@code Table} type. */
    static final ClassName TABLE = ClassName.get(JOOQ_PACKAGE, "Table");

    /** The jOOQ {@code Record} type. */
    static final ClassName RECORD = ClassName.get(JOOQ_PACKAGE, "Record");

    /** The jOOQ {@code Field} type. */
    static final ClassName FIELD = ClassName.get(JOOQ_PACKAGE, "Field");

    /** The framework's translation of a business key into a jOOQ condition. */
    static final ClassName JOOQ_BUSINESS_KEY = ClassName.get(JOOQ_RUNTIME_PACKAGE, "JooqBusinessKey");

    /** The jOOQ {@code TableField} type. */
    static final ClassName TABLE_FIELD = ClassName.get(JOOQ_PACKAGE, "TableField");

    /**
     * The framework's {@code JooqQueryExecutor} — the runtime helper the
     * generated adapter delegates filtered find and count to.
     */
    static final ClassName JOOQ_QUERY_EXECUTOR = ClassName.get(JOOQ_RUNTIME_PACKAGE, "JooqQueryExecutor");

    /**
     * The framework's {@code JooqOwnedRows} — renders the caller's ownership
     * scope as the condition an owned entity's statements are narrowed by.
     */
    static final ClassName JOOQ_OWNED_ROWS = ClassName.get(JOOQ_RUNTIME_PACKAGE, "JooqOwnedRows");

    /** The framework's translation of a filter request into a jOOQ condition. */
    static final ClassName JOOQ_CONDITION_FACTORY = ClassName.get(JOOQ_RUNTIME_PACKAGE, "JooqConditionFactory");

    /** The runtime stating the current tenant in a jOOQ statement. */
    static final ClassName JOOQ_TENANCY = ClassName.get(JOOQ_RUNTIME_PACKAGE, "JooqTenancy");

    private JooqClassNames() {

        // Not instantiable
    }
}
