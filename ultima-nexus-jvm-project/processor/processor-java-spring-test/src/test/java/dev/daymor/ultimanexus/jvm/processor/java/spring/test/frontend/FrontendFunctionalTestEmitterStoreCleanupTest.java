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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how the generated frontend full-stack suite empties the store between tests: through the bean of
 * the backend the entity is persisted through, never through a JPA bean a JDBC or jOOQ application does not have.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendFunctionalTestEmitterStoreCleanupTest {

    /** The entity package. */
    private static final String PACKAGE = "com.example.shipping";

    /** The entity simple name. */
    private static final String ENTITY = "Parcel";

    /** The package the jOOQ code generator writes its {@code Tables} class to. */
    private static final String TABLES_PACKAGE = PACKAGE + ".jooq";

    /** The JPA bean only a JPA-persisted entity's application is sure to have. */
    private static final String ENTITY_MANAGER_FACTORY = "EntityManagerFactory";

    /** The JPA-only test base a Spring Data JDBC, jOOQ or R2DBC suite must not compose. */
    private static final String JPA_BASE = "FTJpaTestBase";

    /** An unsecured application. */
    private static final SecurityRolesResolver.SecurityRoles UNSECURED
        = new SecurityRolesResolver.SecurityRoles(List.of(), List.of(), List.of(), false, TenantResolverOption.HEADER);

    @Test
    @DisplayName("Should truncate through the entity-manager factory when the entity is persisted through JPA")
    void shouldCleanThroughTheEntityManagerFactoryWhenTheEntityIsPersistedThroughJpa() {

        final String suite = emittedFor(OutputAdapterKind.JPA);

        assertThat(suite).contains("private EntityManagerFactory emf;")
            .contains("public EntityManagerFactory getEntityManagerFactory()")
            .contains(JPA_BASE)
            .doesNotContain("cleanDatabase() {");
    }

    // A Spring Data JDBC application has no JPA bean, and truncating the JPA-mapped tables would leave this
    // entity's rows behind for the next test to trip over.
    @Test
    @DisplayName("Should delete through the aggregate template and inject no JPA bean for a JDBC entity")
    void shouldCleanThroughTheAggregateTemplateWhenTheEntityIsPersistedThroughJdbc() {

        final String suite = emittedFor(OutputAdapterKind.JDBC);

        assertThat(suite).contains("private JdbcAggregateTemplate jdbcTemplate;")
            .contains("jdbcTemplate.deleteAll(ParcelEntity.class);")
            .doesNotContain(ENTITY_MANAGER_FACTORY)
            .doesNotContain(JPA_BASE);
    }

    @Test
    @DisplayName("Should delete through the DSL context and inject no JPA bean for a jOOQ entity")
    void shouldCleanThroughTheDslContextWhenTheEntityIsPersistedThroughJooq() {

        final String suite = emittedFor(OutputAdapterKind.JOOQ);

        assertThat(suite).contains("private DSLContext dsl;")
            .contains("import com.example.shipping.jooq.Tables;")
            .contains("dsl.deleteFrom(Tables.PARCEL).execute();")
            .doesNotContain(ENTITY_MANAGER_FACTORY)
            .doesNotContain(JPA_BASE);
    }

    @Test
    @DisplayName("Should delete through the reactive template and inject no JPA bean for an R2DBC entity")
    void shouldCleanThroughTheReactiveTemplateWhenTheEntityIsPersistedThroughR2dbc() {

        final String suite = emittedFor(OutputAdapterKind.R2DBC);

        assertThat(suite).contains("private R2dbcEntityTemplate r2dbcTemplate;")
            .contains("r2dbcTemplate.delete(ParcelEntity.class).all().block();")
            .doesNotContain(ENTITY_MANAGER_FACTORY)
            .doesNotContain(JPA_BASE);
    }

    private static String emittedFor(final OutputAdapterKind store) {

        final EntityMetadata metadata = metadata(store);
        final JavaFile file
            = FrontendFunctionalTestEmitter.emit(metadata, FrontendViewModel.of(metadata, Set.of()), "proc.Name",
                GenerateTestsConfig.TestProfileConfig.defaults(), UNSECURED, StoreFileConfigs.none(), TABLES_PACKAGE);

        assertThat(file).as("a server-rendered frontend gets a full-stack suite").isNotNull();
        return file.toString();
    }

    private static EntityMetadata metadata(final OutputAdapterKind store) {

        final FrontendDirective directive = FrontendDirective.of("", "SERVICE", List.of("htmx"), false, false);
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(store),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final TypeName idType = TypeName.get(UUID.class);

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor("label", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/parcels")
            .persistence("parcel", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
