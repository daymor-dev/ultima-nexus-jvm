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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TenantScopePrecondition} verifying that {@code @TenantScoped} is accepted where a store
 * confines the rows (JPA, Spring Data JDBC, jOOQ and R2DBC under every strategy), and refused, naming the supported
 * path, everywhere else.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantScopePreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** The remedy every refusal names. */
    private static final String JPA_REMEDY = "@PersistJpa";

    @ParameterizedTest
    @EnumSource(TenantStrategyKind.class)
    @DisplayName("Should accept a tenant-scoped entity persisted through JPA under every strategy")
    void shouldAcceptTenantScopeWhenStoreIsJpa(final TenantStrategyKind strategy) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = TenantScopePrecondition.check(plan(OutputAdapterKind.JPA),
            TenantScope.of(true, strategy), subject(), environment);

        // Assert
        assertThat(supported).as("Hibernate confines the rows").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "JDBC", "JOOQ"
    })
    @DisplayName("Should accept a row-level tenant-scoped entity persisted through Spring Data JDBC or jOOQ")
    void shouldAcceptRowLevelTenantScopeWhenStoreStatesTheTenantColumn(final OutputAdapterKind store) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = TenantScopePrecondition.check(plan(store), rowLevel(), subject(), environment);

        // Assert
        assertThat(supported).as("the generated adapter states the tenant in every statement").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "JDBC", "JOOQ"
    })
    @DisplayName("Should accept the schema strategy on Spring Data JDBC or jOOQ")
    void shouldAcceptSchemaStrategyWhenStoreRoutesToTheTenantSchema(final OutputAdapterKind store) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = TenantScopePrecondition.check(plan(store),
            TenantScope.of(true, TenantStrategyKind.SCHEMA), subject(), environment);

        // Assert
        assertThat(supported).as("the tenancy runtime routes every connection to the tenant's schema").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept a row-level tenant-scoped entity whose JPA store sits beside a jOOQ store")
    void shouldAcceptRowLevelTenantScopeWhenJooqStoreSitsBesideJpa() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = TenantScopePrecondition.check(plan(OutputAdapterKind.JPA, OutputAdapterKind.JOOQ),
            rowLevel(), subject(), environment);

        // Assert
        assertThat(supported).as("both stores confine the rows by the same column").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept the schema strategy when a Spring Data JDBC store sits beside JPA")
    void shouldAcceptSchemaStrategyWhenJdbcStoreSitsBesideJpa() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = TenantScopePrecondition.check(plan(OutputAdapterKind.JPA, OutputAdapterKind.JDBC),
            TenantScope.of(true, TenantStrategyKind.SCHEMA), subject(), environment);

        // Assert
        assertThat(supported).as("the one routed DataSource serves Hibernate and the JDBC reads alike").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(TenantStrategyKind.class)
    @DisplayName("Should accept a tenant-scoped reactive entity persisted through R2DBC under every strategy")
    void shouldAcceptTenantScopeWhenReactiveEntityIsPersistedThroughR2dbc(final TenantStrategyKind strategy) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final AdapterPlan reactive
            = new AdapterPlan(Set.of(InputAdapterKind.REACTIVE_REST), Set.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);

        // Act
        final boolean supported
            = TenantScopePrecondition.check(reactive, TenantScope.of(true, strategy), subject(), environment);

        // Assert
        assertThat(supported).as("the R2DBC adapter states the tenant of the pipeline in every statement").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should refuse a tenant-scoped reactive entity that keeps no relational store")
    void shouldRefuseTenantScopeWhenReactiveEntityHasNoRelationalStore() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final AdapterPlan reactive
            = new AdapterPlan(Set.of(InputAdapterKind.REACTIVE_REST), Set.of(OutputAdapterKind.MESSAGING_REACTIVE),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);

        // Act
        final boolean supported = TenantScopePrecondition.check(reactive, rowLevel(), subject(), environment);

        // Assert
        assertThat(supported).as("a reactive entity without a store keeps no rows to confine").isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("without a relational store")
            .contains("R2DBC (@PersistR2dbc)");
    }

    @Test
    @DisplayName("Should refuse a tenant-scoped entity that keeps no relational store")
    void shouldRefuseTenantScopeWhenEntityHasNoRelationalStore() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported
            = TenantScopePrecondition.check(plan(OutputAdapterKind.HTTP), rowLevel(), subject(), environment);

        // Assert
        assertThat(supported).as("a store-free entity keeps no rows to confine").isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("without a relational store (its outputs: http)")
            .contains(JPA_REMEDY);
    }

    @Test
    @DisplayName("Should stay inert for an entity that is not tenant-scoped")
    void shouldStayInertWhenEntityIsNotTenantScoped() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported
            = TenantScopePrecondition.check(plan(OutputAdapterKind.JDBC), TenantScope.NONE, subject(), environment);

        // Assert
        assertThat(supported).as("nothing was declared").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static TenantScope rowLevel() {

        return TenantScope.of(true, TenantStrategyKind.ROW_LEVEL);
    }

    private static AdapterPlan plan(final OutputAdapterKind... outputs) {

        return new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(outputs), EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null);
    }

    private static FakeSourceType subject() {

        return FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
    }
}
