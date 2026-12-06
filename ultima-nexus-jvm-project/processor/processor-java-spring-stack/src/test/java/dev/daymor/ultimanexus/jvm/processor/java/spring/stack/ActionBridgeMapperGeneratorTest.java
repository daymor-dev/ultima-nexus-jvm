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

class ActionBridgeMapperGeneratorTest {

    /** Source package of the entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity's simple name. */
    private static final String ENTITY = "Invitation";

    /** The package of the id type. */
    private static final String UTIL_PACKAGE = "java.util";

    /** The simple name of the id type. */
    private static final String UUID_NAME = "UUID";

    /** The processor name stamped on the generated mapper. */
    private static final String PROCESSOR = "com.example.Processor";

    /** The generated tenant discriminator member. */
    private static final String TENANT_ID = "tenantId";

    /** The ignore emitted for the generated tenant discriminator. */
    private static final String TENANT_ID_IGNORED
        = "@Mapping(\n      target = \"" + TENANT_ID + "\",\n      ignore = true\n  )";

    /** The generated soft-delete flag member. */
    private static final String DELETED = "\"deleted\"";

    /** The action bridge method that builds the entity from the source record. */
    private static final String TO_MODEL = "InvitationEntity toModel(Invitation source)";

    @Test
    void shouldIgnoreTheTenantDiscriminatorWhenTheActionBuildsTheEntityOfRowLevelTenantScopedEntity() {

        final String code = generate(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL));

        assertThat(code).contains(TO_MODEL).contains(TENANT_ID_IGNORED);
    }

    @Test
    void shouldNotMentionTheTenantDiscriminatorForAnEntityThatIsNotTenantScoped() {

        final String code = generate(TenantScope.NONE);

        assertThat(code).contains(TO_MODEL).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreTheTenantDiscriminatorSchemaPerTenantEntityDoesNotHave() {

        final String code = generate(TenantScope.of(true, TenantStrategyKind.SCHEMA));

        assertThat(code).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreTheTenantDiscriminatorTheR2dbcEntityBuilderDoesNotHave() {

        final String code = generate(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), OutputAdapterKind.R2DBC);

        assertThat(code).contains(TO_MODEL).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreTheTenantDiscriminatorTheJdbcEntityBuilderDoesNotHave() {

        final String code = generate(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), OutputAdapterKind.JDBC);

        assertThat(code).contains(TO_MODEL).doesNotContain(TENANT_ID);
    }

    @Test
    void shouldNotIgnoreTheDeletedFlagTheR2dbcEntityBuilderDoesNotHave() {

        final String r2dbc
            = new ActionBridgeMapperGenerator(restorable(OutputAdapterKind.R2DBC), PROCESSOR).generate().toString();
        final String jpa
            = new ActionBridgeMapperGenerator(restorable(OutputAdapterKind.JPA), PROCESSOR).generate().toString();

        assertThat(r2dbc).contains(TO_MODEL).doesNotContain(DELETED);
        assertThat(jpa).contains(TO_MODEL).contains(DELETED);
    }

    private static String generate(final TenantScope scope) {

        return generate(scope, OutputAdapterKind.JPA);
    }

    private static String generate(final TenantScope scope, final OutputAdapterKind output) {

        return new ActionBridgeMapperGenerator(metadata(scope, EnumSet.of(output)), PROCESSOR).generate().toString();
    }

    private static EntityMetadata metadata(final TenantScope scope, final Set<OutputAdapterKind> outputs) {

        return entityMetadata(new PersistenceFlags(false, false, false, scope, OwnershipConfig.none()),
            PersistenceConfig.EMPTY, outputs);
    }

    private static EntityMetadata restorable(final OutputAdapterKind output) {

        return entityMetadata(new PersistenceFlags(false, false, true, TenantScope.NONE, OwnershipConfig.none()),
            new PersistenceConfig(false, false, false, List.of(), List.of(), true, PersistenceConfig.TableShape.EMPTY),
            EnumSet.of(output));
    }

    private static EntityMetadata entityMetadata(
        final PersistenceFlags flags, final PersistenceConfig config, final Set<OutputAdapterKind> outputs) {

        final ClassName source = ClassName.get(PACKAGE_NAME, ENTITY);
        final ClassName entity = ClassName.get(PACKAGE_NAME, ENTITY + "Entity");
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY, source, entity, DtoTypology.SAME)
            .idTypeInfo(ClassName.get(UTIL_PACKAGE, UUID_NAME), ClassName.get(UTIL_PACKAGE, UUID_NAME))
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/invitations")
            .persistence("invitation", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""), config)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), outputs))
            .build();
    }
}
