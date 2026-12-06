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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ManagedEntityColumns}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ManagedEntityColumnsTest {

    /** Source package of the entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity's simple name. */
    private static final String ENTITY = "Ticket";

    /** The package of the id type. */
    private static final String UTIL_PACKAGE = "java.util";

    /** The simple name of the id type. */
    private static final String UUID_NAME = "UUID";

    /** The generated tenant discriminator member. */
    private static final String TENANT_ID = "tenantId";

    @Test
    void shouldIgnoreTheTenantDiscriminatorOfRowLevelTenantScopedEntity() {

        final EntityMetadata metadata = metadata(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL));

        assertThat(ManagedEntityColumns.of(metadata, false)).contains(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreTheTenantDiscriminatorWhenReadingBack() {

        final EntityMetadata metadata = metadata(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL));

        assertThat(ManagedEntityColumns.of(metadata, true)).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreAnythingForAnEntityThatIsNotTenantScoped() {

        final EntityMetadata metadata = metadata(TenantScope.NONE);

        assertThat(ManagedEntityColumns.of(metadata, false)).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreMemberSchemaPerTenantEntityDoesNotHave() {

        final EntityMetadata metadata = metadata(TenantScope.of(true, TenantStrategyKind.SCHEMA));

        assertThat(ManagedEntityColumns.of(metadata, false)).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreTheTenantDiscriminatorTheR2dbcEntityBuilderDoesNotHave() {

        final EntityMetadata metadata
            = metadata(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), EnumSet.of(OutputAdapterKind.R2DBC));

        assertThat(ManagedEntityColumns.of(metadata, false)).doesNotContain(TENANT_ID);
        assertThat(ManagedEntityColumns.frameworkManaged(metadata)).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreTheTenantDiscriminatorTheJdbcEntityBuilderDoesNotHave() {

        final EntityMetadata metadata
            = metadata(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), EnumSet.of(OutputAdapterKind.JDBC));

        assertThat(ManagedEntityColumns.of(metadata, false)).doesNotContain(TENANT_ID);
        assertThat(ManagedEntityColumns.frameworkManaged(metadata)).doesNotContain(TENANT_ID);
    }

    private static EntityMetadata metadata(final TenantScope scope) {

        return metadata(scope, EnumSet.of(OutputAdapterKind.JPA));
    }

    private static EntityMetadata metadata(final TenantScope scope, final Set<OutputAdapterKind> outputs) {

        final ClassName type = ClassName.get(PACKAGE_NAME, ENTITY);
        final DtoTypology typology = DtoTypology.split(ClassName.get(PACKAGE_NAME, "TicketRequest"),
            ClassName.get(PACKAGE_NAME, "TicketResponse"), null, ClassName.get(PACKAGE_NAME, "TicketModel"),
            ClassName.get(PACKAGE_NAME, "TicketDtoMapper"), ClassName.get(PACKAGE_NAME, "TicketEntityMapper"));
        final PersistenceFlags flags = new PersistenceFlags(false, false, false, scope, OwnershipConfig.none());
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY, type, type, typology)
            .idTypeInfo(ClassName.get(UTIL_PACKAGE, UUID_NAME), ClassName.get(UTIL_PACKAGE, UUID_NAME))
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.CONCRETE_CLASS, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), outputs))
            .build();
    }
}
