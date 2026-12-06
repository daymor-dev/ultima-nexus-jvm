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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import com.squareup.javapoet.ClassName;

/**
 * The type names a generated test writes the entity's store through directly: the store handles of jOOQ, Spring Data
 * JDBC and R2DBC, and the framework types confining those writes to a tenant.
 *
 * {@snippet :
 * typeBuilder.addField(FieldSpec.builder(StoreClassNames.JDBC_AGGREGATE_TEMPLATE, "jdbcTemplate").build());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class StoreClassNames {

    /** jOOQ {@code DSLContext} — autowired by a jOOQ-entity functional test for table cleanup. */
    public static final ClassName DSL_CONTEXT = ClassName.get("org.jooq", "DSLContext");

    /** {@code JdbcAggregateTemplate} — the blocking store handle a generated JDBC FT truncates through. */
    public static final ClassName JDBC_AGGREGATE_TEMPLATE
        = ClassName.get("org.springframework.data.jdbc.core", "JdbcAggregateTemplate");

    /** {@code NamedParameterJdbcOperations} — the SQL handle a generated JDBC FT writes join rows through. */
    public static final ClassName NAMED_JDBC
        = ClassName.get("org.springframework.jdbc.core.namedparam", "NamedParameterJdbcOperations");

    /**
     * Framework {@code JdbcTenancy} — confines the rows a generated JDBC FT writes behind the application to the
     * tenant the suite runs as.
     */
    public static final ClassName JDBC_TENANCY
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.jdbc", "JdbcTenancy");

    /**
     * Framework {@code R2dbcTenancy} — confines the rows a generated R2DBC FT writes behind the application to the
     * suite's tenant.
     */
    public static final ClassName R2DBC_TENANCY
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.r2dbc", "R2dbcTenancy");

    /** {@code R2dbcEntityTemplate} — the reactive store handle a generated FT truncates through. */
    public static final ClassName R2DBC_ENTITY_TEMPLATE
        = ClassName.get("org.springframework.data.r2dbc.core", "R2dbcEntityTemplate");

    /** The package of the Spring Data relational query types. */
    public static final String RELATIONAL_QUERY_PKG = "org.springframework.data.relational.core.query";

    /** Spring Data relational {@code Query} — selects the one row a reactive FT mutates behind the server's back. */
    public static final ClassName RELATIONAL_QUERY = ClassName.get(RELATIONAL_QUERY_PKG, "Query");

    /** Spring Data relational {@code Criteria} — names the row a reactive FT mutates by its id. */
    public static final ClassName RELATIONAL_CRITERIA = ClassName.get(RELATIONAL_QUERY_PKG, "Criteria");

    private StoreClassNames() {

        // Not instantiable
    }
}
