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
 * Centralises the reactive-port, Spring Data R2DBC, Reactor, and
 * R2DBC-runtime {@link ClassName} constants the
 * {@link R2dbcOutputAdapterGenerator} emits into generated source.
 *
 * <p>
 * Following the framework's import rule for code generators, every
 * {@code (package, simple-name)} pair the reactive R2DBC adapter emits
 * lives here as a named constant rather than an inline string, so the
 * generated source stays free of fully-qualified type names and the
 * dependencies on the reactive ports, {@code R2dbcEntityTemplate}, Reactor,
 * and the {@code ReactorFlow} bridge are visible to tooling.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec template = FieldSpec.builder(R2dbcClassNames.R2DBC_ENTITY_TEMPLATE, "template").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
@SuppressWarnings("PMD.LongVariable")
final class R2dbcClassNames {

    /** The reactive output-port package. */
    private static final String REACTIVE_PORT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.port.output.reactive";

    /** The package the neutral security contract types live in. */
    private static final String SECURITY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The package the neutral tenancy contract types live in. */
    private static final String TENANCY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** The Spring Data R2DBC core package. */
    private static final String R2DBC_CORE_PACKAGE = "org.springframework.data.r2dbc.core";

    /** The Spring Data relational query package. */
    private static final String RELATIONAL_QUERY_PACKAGE = "org.springframework.data.relational.core.query";

    /** The framework's R2DBC-runtime support package. */
    private static final String R2DBC_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc";

    /** The relational runtime shared by the reactive and blocking relational backends. */
    private static final String RELATIONAL_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.relational";

    /** The reactive save output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_SAVE = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortSave");

    /** The reactive link output port, writing a join table. */
    static final ClassName REACTIVE_OUTPUT_PORT_LINK = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortLink");

    /** {@code ReactiveOutputPortLinkOwned} — the link port of an owned target, answering whether it is in scope. */
    static final ClassName REACTIVE_OWNED_LINK_PORT
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortLinkOwned");

    /** The reactive find-by-business-key output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_BY_BUSINESS_KEY
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindByBusinessKey");

    /** The reactive owned find-by-business-key output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_BY_BUSINESS_KEY_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindByBusinessKeyOwned");

    /** The translation of a business key into relational criteria. */
    static final ClassName RELATIONAL_BUSINESS_KEY = ClassName.get(RELATIONAL_RUNTIME_PACKAGE, "RelationalBusinessKey");

    /** The reactive find-by-id output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_BY_ID
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindById");

    /** The reactive exists-by-id output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_EXISTS_BY_ID
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortExistsById");

    /** The reactive update-by-id output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_UPDATE_BY_ID
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortUpdateById");

    /** The reactive compare-and-set output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_UPDATE_BY_ID_IF
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortUpdateByIdIf");

    /** The reactive owned compare-and-set output port, narrowed to the caller's scope. */
    static final ClassName REACTIVE_OUTPUT_PORT_UPDATE_BY_ID_IF_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortUpdateByIdIfOwned");

    /** The reactive delete-by-id output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_DELETE_BY_ID
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortDeleteById");

    /** The reactive restore-by-id output port, bringing a soft-deleted row back. */
    static final ClassName REACTIVE_OUTPUT_PORT_RESTORE_BY_ID
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortRestoreById");

    /** The reactive output port streaming the soft-deleted rows. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_ALL_DELETED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindAllDeleted");

    /** The reactive restore-by-id output port of an owned entity, taking the caller's scope as data. */
    static final ClassName REACTIVE_OUTPUT_PORT_RESTORE_BY_ID_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortRestoreByIdOwned");

    /** The reactive output port of an owned entity streaming the caller's soft-deleted rows. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_ALL_DELETED_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindAllDeletedOwned");

    /** The reactive unfiltered find-all output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_ALL
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindAll");

    /** The reactive filtered find-all output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_ALL_FILTERED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindAllFiltered");

    /** The reactive filtered-count output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_COUNT_FILTERED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortCountFiltered");

    /** The reactive aggregate output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_AGGREGATE_FILTERED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortAggregateFiltered");

    /** The reactive owned aggregate output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_AGGREGATE_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortAggregateOwned");

    /** The reactive owned find-all output port, taking the caller's scope as data. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_ALL_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindAllOwned");

    /** The reactive owned count output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_COUNT_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortCountOwned");

    /** The reactive owned find-by-id output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_FIND_BY_ID_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortFindByIdOwned");

    /** The reactive owned by-id write output port. */
    static final ClassName REACTIVE_OUTPUT_PORT_WRITE_BY_ID_OWNED
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortWriteByIdOwned");

    /** The reactive output port answering whether the parent an owned child names is writable. */
    static final ClassName REACTIVE_OUTPUT_PORT_WRITABLE_PARENT
        = ClassName.get(REACTIVE_PORT_PACKAGE, "ReactiveOutputPortWritableParent");

    /** The check that a reference to an owned entity names a row the caller may read. */
    static final ClassName R2DBC_OWNED_REFERENCE = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcOwnedReference");

    /** The narrowing of an R2DBC entity to the rows whose parent the caller may reach. */
    static final ClassName R2DBC_PARENT_REACH = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcParentReach");

    /** The resolved row scope a narrowed method takes, carrying the caller as data. */
    static final ClassName OWNERSHIP_SCOPE = ClassName.get(SECURITY_CONTRACT_PACKAGE, "OwnershipScope");

    /** The Spring Data {@code R2dbcEntityOperations} interface, which the confined template implements. */
    static final ClassName R2DBC_ENTITY_OPERATIONS = ClassName.get(R2DBC_CORE_PACKAGE, "R2dbcEntityOperations");

    /** The runtime confining a tenant-scoped entity's statements to the pipeline's tenant. */
    static final ClassName R2DBC_TENANCY = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcTenancy");

    /** The request's tenant holder. */
    static final ClassName TENANT_CONTEXT = ClassName.get(TENANCY_CONTRACT_PACKAGE, "TenantContext");

    /** The Spring Data {@code R2dbcEntityTemplate} entry point. */
    static final ClassName R2DBC_ENTITY_TEMPLATE = ClassName.get(R2DBC_CORE_PACKAGE, "R2dbcEntityTemplate");

    /** The Spring Data {@code Query} builder. */
    static final ClassName QUERY = ClassName.get(RELATIONAL_QUERY_PACKAGE, "Query");

    /** The Spring Data {@code Criteria} builder. */
    static final ClassName CRITERIA = ClassName.get(RELATIONAL_QUERY_PACKAGE, "Criteria");

    /** The translator turning a framework filter into relational criteria. */
    static final ClassName RELATIONAL_CRITERIA_FACTORY
        = ClassName.get(RELATIONAL_RUNTIME_PACKAGE, "RelationalCriteriaFactory");

    /** The reactive resolver narrowing a query to the rows the current subscriber owns. */
    static final ClassName R2DBC_OWNERSHIP_RESOLVER = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcOwnershipResolver");

    /** The Spring Data {@code Update} builder. */
    static final ClassName UPDATE = ClassName.get(RELATIONAL_QUERY_PACKAGE, "Update");

    /**
     * The framework's {@code R2dbcQueryExecutor} — the reactive runtime
     * helper the generated adapter delegates filtered find and count to.
     */
    static final ClassName R2DBC_QUERY_EXECUTOR = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcQueryExecutor");

    /** The runtime rewriting the join tables and child collections Spring Data R2DBC does not map. */
    static final ClassName R2DBC_RELATION_ROWS = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcRelationRows");

    /** The description of a many-to-many join table. */
    static final ClassName RELATIONAL_LINKS = ClassName.get(RELATIONAL_RUNTIME_PACKAGE, "RelationalLinks");

    /** The description of a one-to-many child table. */
    static final ClassName CHILD_LINKS = ClassName.get(RELATIONAL_RUNTIME_PACKAGE, "ChildLinks");

    /**
     * The framework's {@code R2dbcConditionalWriter} — the reactive runtime
     * helper the generated adapter delegates the compare-and-set write to.
     */
    static final ClassName R2DBC_CONDITIONAL_WRITER = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcConditionalWriter");

    /**
     * The framework's {@code R2dbcAggregateExecutor} — the reactive runtime
     * helper the generated adapter delegates the grouped aggregate to.
     */
    static final ClassName R2DBC_AGGREGATE_EXECUTOR = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcAggregateExecutor");

    /**
     * The framework's {@code R2dbcSoftDelete} — the reactive runtime helper that hides, restores and lists the
     * soft-deleted rows of a table, and names the criteria that keeps every read to the visible ones.
     */
    static final ClassName R2DBC_SOFT_DELETE = ClassName.get(R2DBC_RUNTIME_PACKAGE, "R2dbcSoftDelete");

    private R2dbcClassNames() {

        // Not instantiable
    }
}
