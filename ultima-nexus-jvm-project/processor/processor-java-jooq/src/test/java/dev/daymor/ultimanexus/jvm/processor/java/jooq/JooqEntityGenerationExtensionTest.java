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

package dev.daymor.ultimanexus.jvm.processor.java.jooq;

import java.util.EnumSet;
import java.util.List;
import java.util.ServiceLoader;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JooqEntityGenerationExtension}, which makes the migration of a soft-deleting jOOQ entity
 * create the flag column the generated entity maps.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqEntityGenerationExtensionTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldCreateTheFlagColumnWhenJooqEntitySoftDeletes() {

        final List<SpecialColumn> columns
            = new JooqEntityGenerationExtension().specialColumns(metadata(true, OutputAdapterKind.JOOQ));

        assertThat(columns).singleElement().satisfies(column -> {

            assertThat(column.name()).as("the column the entity maps").isEqualTo("deleted");
            assertThat(column.sqlType()).isEqualTo("boolean");
            assertThat(column.nullable()).as("every row is either live or deleted").isFalse();
            assertThat(column.addDefault()).as("rows that predate the column are live").isEqualTo("false");
        });
    }

    @Test
    void shouldAddNoColumnWhenTheEntityDoesNotSoftDelete() {

        assertThat(new JooqEntityGenerationExtension().specialColumns(metadata(false, OutputAdapterKind.JOOQ)))
            .isEmpty();
    }

    @Test
    void shouldAddNoColumnWhenTheEntityIsNotStoredOverJooq() {

        assertThat(new JooqEntityGenerationExtension().specialColumns(metadata(true, OutputAdapterKind.JPA)))
            .as("the Hibernate backend owns the flag of a JPA entity")
            .isEmpty();
    }

    @Test
    void shouldCreateTheTenantColumnWhenEntityIsTenantScopedRowLevel() {

        final List<SpecialColumn> columns = new JooqEntityGenerationExtension()
            .specialColumns(tenantScoped(TenantStrategyKind.ROW_LEVEL, OutputAdapterKind.JOOQ));

        assertThat(columns).singleElement().satisfies(column -> {

            assertThat(column.name()).as("the column every store names alike").isEqualTo("tenant_id");
            assertThat(column.sqlType()).isEqualTo("varchar(255)");
            assertThat(column.nullable()).as("a row with no tenant would be visible to none").isFalse();
        });
    }

    @Test
    void shouldAddNoTenantColumnWhenEntityIsTenantScopedBySchema() {

        assertThat(new JooqEntityGenerationExtension()
            .specialColumns(tenantScoped(TenantStrategyKind.SCHEMA, OutputAdapterKind.JOOQ))).isEmpty();
    }

    @Test
    void shouldAddNoTenantColumnWhenTenantScopedEntityIsNotStoredThroughThisStore() {

        assertThat(new JooqEntityGenerationExtension()
            .specialColumns(tenantScoped(TenantStrategyKind.ROW_LEVEL, OutputAdapterKind.JPA)))
            .as("the Hibernate backend owns the column of a JPA entity")
            .isEmpty();
    }

    @Test
    void shouldBeDiscoverableThroughTheServiceLoader() {

        final List<Class<?>> registered = ServiceLoader.load(EntityGenerationExtension.class)
            .stream()
            .<Class<?>>map(ServiceLoader.Provider::type)
            .toList();

        assertThat(registered).as("the processor path finds it without configuration")
            .contains(JooqEntityGenerationExtension.class);
    }

    private static EntityMetadata tenantScoped(final TenantStrategyKind strategy, final OutputAdapterKind store) {

        return metadata(
            new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none()), store);
    }

    private static EntityMetadata metadata(final boolean softDelete, final OutputAdapterKind store) {

        return metadata(PersistenceFlags.of(false, false, softDelete), store);
    }

    private static EntityMetadata metadata(final PersistenceFlags flags, final OutputAdapterKind store) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store));

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
