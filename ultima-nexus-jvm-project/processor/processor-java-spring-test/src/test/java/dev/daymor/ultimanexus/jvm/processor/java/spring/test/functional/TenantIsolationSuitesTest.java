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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenancyTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the two-tenant isolation suites a tenant-scoped entity's
 * functional test mixes in, and for when its suites run as a tenant at all.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantIsolationSuitesTest {

    /** The id type of the entity under test. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The package the entity is declared in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity under test. */
    private static final String ENTITY_NAME = "Ticket";

    /** Every read the suites look at. */
    private static final ControllerSurfaceFlags.Reads ALL_READS
        = new ControllerSurfaceFlags.Reads(true, true, true, false);

    /** Every write the suites look at. */
    private static final ControllerSurfaceFlags.Writes ALL_WRITES
        = new ControllerSurfaceFlags.Writes(true, true, true, true, false);

    @Test
    @DisplayName("Should mix every isolation suite when a row-level entity serves every operation")
    void shouldMixEveryIsolationSuiteWhenRowLevelEntityServesEveryOperation() {

        // Act
        final List<ClassName> suites
            = TenantIsolationSuites.interfaces(metadata(TenantStrategyKind.ROW_LEVEL), flags(ALL_READS, ALL_WRITES));

        // Assert
        assertThat(suites).containsExactly(TenancyTestClassNames.TENANT_LIST_ISOLATION,
            TenancyTestClassNames.TENANT_READ_ISOLATION, TenancyTestClassNames.TENANT_UPDATE_ISOLATION,
            TenancyTestClassNames.TENANT_DELETE_ISOLATION);
    }

    @Test
    @DisplayName("Should ask the second tenant too when tenants are schemas")
    void shouldMixEveryIsolationSuiteWhenTenantsAreSchemas() {

        // Act
        final List<ClassName> suites
            = TenantIsolationSuites.interfaces(metadata(TenantStrategyKind.SCHEMA), flags(ALL_READS, ALL_WRITES));

        // Assert
        assertThat(suites).containsExactly(TenancyTestClassNames.TENANT_LIST_ISOLATION,
            TenancyTestClassNames.TENANT_READ_ISOLATION, TenancyTestClassNames.TENANT_UPDATE_ISOLATION,
            TenancyTestClassNames.TENANT_DELETE_ISOLATION);
    }

    @Test
    @DisplayName("Should mix no by-id suite when the entity cannot be read by id")
    void shouldMixOnlyListSuiteWhenEntityHasNoFindById() {

        // Act
        final List<ClassName> suites = TenantIsolationSuites.interfaces(metadata(TenantStrategyKind.ROW_LEVEL),
            flags(new ControllerSurfaceFlags.Reads(false, false, true, false), ALL_WRITES));

        // Assert
        assertThat(suites).containsExactly(TenancyTestClassNames.TENANT_LIST_ISOLATION);
    }

    @Test
    @DisplayName("Should mix no isolation suite when the entity belongs to no tenant")
    void shouldMixNoIsolationSuiteWhenEntityIsNotTenantScoped() {

        // Act
        final List<ClassName> suites = TenantIsolationSuites.interfaces(metadata(null), flags(ALL_READS, ALL_WRITES));

        // Assert
        assertThat(suites).isEmpty();
        assertThat(TenantTestBinding.applies(metadata(null))).isFalse();
    }

    @Test
    @DisplayName("Should run as a tenant, recording it in a column only under row-level tenancy")
    void shouldBindTenantAndRecordColumnOnlyForRowLevelEntity() {

        // Act / Assert
        assertThat(TenantTestBinding.applies(metadata(TenantStrategyKind.ROW_LEVEL))).isTrue();
        assertThat(TenantTestBinding.applies(metadata(TenantStrategyKind.SCHEMA))).isTrue();
        assertThat(TenantTestBinding.recordsTenantColumn(metadata(TenantStrategyKind.ROW_LEVEL))).isTrue();
        assertThat(TenantTestBinding.recordsTenantColumn(metadata(TenantStrategyKind.SCHEMA))).isFalse();
    }

    @Test
    @DisplayName("Should provision the owning tenant's schema before the isolation suite names it")
    void shouldProvisionTheOwningTenantBeforeTheSuiteNamesIt() {

        // Act
        final String override = TenantTestBinding.provisionedOwningTenant().toString();

        // Assert
        assertThat(override).contains("String owningTenant()").contains("return provisioned(\"acme\")");
    }

    private static ControllerSurfaceFlags flags(
        final ControllerSurfaceFlags.Reads reads, final ControllerSurfaceFlags.Writes writes) {

        return new ControllerSurfaceFlags(reads, ControllerSurfaceFlags.Queries.NONE, writes,
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }

    private static EntityMetadata metadata(final TenantStrategyKind strategy) {

        final TenantScope scope;

        if (strategy == null) {

            scope = TenantScope.NONE;
        } else {

            scope = TenantScope.of(true, strategy);
        }
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD,
                new PersistenceFlags(false, false, false, scope, OwnershipConfig.none()),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
