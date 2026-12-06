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
 * Centralises the Spring Data JDBC {@link ClassName} constants the
 * {@link JdbcOutputAdapterGenerator} emits into generated source.
 *
 * <p>
 * Following the framework's import rule for code generators, every
 * {@code (package, simple-name)} pair the JDBC output adapter emits lives
 * here as a named constant rather than an inline string, so the generated
 * source stays free of fully-qualified type names and the dependency on
 * Spring Data JDBC is visible to tooling.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec template = FieldSpec.builder(JdbcStackClassNames.JDBC_AGGREGATE_TEMPLATE, "template").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcStackClassNames {

    /** The Spring JDBC simple-client package. */
    private static final String SIMPLE_JDBC_PACKAGE = "org.springframework.jdbc.core.simple";

    /** The JDK SQL package. */
    private static final String JAVA_SQL = "java.sql";

    /** The Spring Data JDBC core package. */
    private static final String JDBC_CORE_PACKAGE = "org.springframework.data.jdbc.core";

    /** The framework's JDBC persistence runtime package. */
    private static final String JDBC_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.jdbc";

    /** The Spring JDBC named-parameter package. */
    private static final String NAMED_PARAM_PACKAGE = "org.springframework.jdbc.core.namedparam";

    /** The relational runtime package, which holds the descriptions of the tables a collection is stored in. */
    private static final String RELATIONAL_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.relational";

    /** The framework's neutral pagination contract package. */
    private static final String PAGINATION_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

    /** The tenancy contract package. */
    private static final String TENANCY_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** The Spring Data relational query package. */
    private static final String RELATIONAL_QUERY_PACKAGE = "org.springframework.data.relational.core.query";

    /** The blocking Spring Data JDBC entry point the adapter is injected with. */
    static final ClassName JDBC_AGGREGATE_TEMPLATE = ClassName.get(JDBC_CORE_PACKAGE, "JdbcAggregateTemplate");

    /** The interface {@link #JDBC_AGGREGATE_TEMPLATE} implements, held by the adapter. */
    static final ClassName JDBC_AGGREGATE_OPERATIONS = ClassName.get(JDBC_CORE_PACKAGE, "JdbcAggregateOperations");

    /** The named-parameter operations the aggregate surface is composed over. */
    static final ClassName NAMED_JDBC_OPERATIONS = ClassName.get(NAMED_PARAM_PACKAGE, "NamedParameterJdbcOperations");

    /** The framework's neutral page contract the filtered find surface returns. */
    static final ClassName PAGE = ClassName.get(PAGINATION_PACKAGE, "Page");

    /** The framework's aggregate executor for the JDBC backend. */
    static final ClassName JDBC_AGGREGATE_EXECUTOR = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcAggregateExecutor");

    /** The framework's filtered find and count executor for the JDBC backend. */
    static final ClassName JDBC_QUERY_EXECUTOR = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcQueryExecutor");

    /** The lookups that resolve a filter reaching through a relationship. */
    static final ClassName JDBC_RELATIONSHIP_LOOKUPS = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcRelationshipLookups");

    /** The framework's owned-row access, narrowing an owned entity's by-id statements to the caller's scope. */
    static final ClassName JDBC_OWNED_ROWS = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcOwnedRows");

    /** The framework's compare-and-set writer for the JDBC backend. */
    static final ClassName JDBC_CONDITIONAL_WRITER = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcConditionalWriter");

    /** The framework's soft-delete helper for the JDBC backend. */
    static final ClassName JDBC_SOFT_DELETE = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcSoftDelete");

    /** The framework's business-key lookup for the JDBC backend. */
    static final ClassName JDBC_BUSINESS_KEY_LOOKUP = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcBusinessKeyLookup");

    /** The runtime confining a tenant-scoped entity's statements to the current tenant. */
    static final ClassName JDBC_TENANCY = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcTenancy");

    /** The holder of the tenant the current request resolved. */
    static final ClassName TENANT_CONTEXT = ClassName.get(TENANCY_PACKAGE, "TenantContext");

    /** The Spring Data relational criteria the link read side correlates with. */
    static final ClassName CRITERIA = ClassName.get(RELATIONAL_QUERY_PACKAGE, "Criteria");

    /** The runtime rewriting the join tables and child collections the aggregate does not own. */
    static final ClassName JDBC_RELATION_ROWS = ClassName.get(JDBC_RUNTIME_PACKAGE, "JdbcRelationRows");

    /** The description of a many-to-many join table. */
    static final ClassName RELATIONAL_LINKS = ClassName.get(RELATIONAL_RUNTIME_PACKAGE, "RelationalLinks");

    /** The description of a one-to-many child table. */
    static final ClassName CHILD_LINKS = ClassName.get(RELATIONAL_RUNTIME_PACKAGE, "ChildLinks");

    /** {@code JdbcClient}, the SQL client the generated file-metadata repository runs its statements through. */
    static final ClassName JDBC_CLIENT = ClassName.get(SIMPLE_JDBC_PACKAGE, "JdbcClient");

    /** {@code java.sql.ResultSet}, a row of the file table. */
    static final ClassName RESULT_SET = ClassName.get(JAVA_SQL, "ResultSet");

    /** {@code java.sql.SQLException}, what reading a column may throw. */
    static final ClassName SQL_EXCEPTION = ClassName.get(JAVA_SQL, "SQLException");

    private JdbcStackClassNames() {

        // Not instantiable
    }
}
