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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code mutateAndPersistEntity} back door of {@link ConditionalRequestAccessMethods}: it changes
 * the stored row through the persistence the application actually uses.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConditionalRequestAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The JPA type a reactive or JDBC back door must not use. */
    private static final String ENTITY_MANAGER = "EntityManager";

    /** The package the jOOQ code generator puts its {@code Tables} class in. */
    private static final String JOOQ_PACKAGE = "com.example.jooq";

    /** The statement opening the jOOQ back door. */
    private static final String DSL_UPDATE = "dsl.update(com.example.jooq.Tables.PARCEL)";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Parcel";

    @Test
    void shouldMutateThroughTheR2dbcTemplateWhenEntityIsStoredOverR2dbc() {

        final String body = backDoor(EnumSet.of(InputAdapterKind.REACTIVE_REST), OutputAdapterKind.R2DBC);

        assertThat(body).contains("r2dbcTemplate").doesNotContain("emf").doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldMutateThroughTheJdbcTemplateWhenEntityIsStoredOverJdbc() {

        final String body = backDoor(EnumSet.of(InputAdapterKind.REST), OutputAdapterKind.JDBC);

        assertThat(body).contains("jdbcTemplate").doesNotContain("emf").doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldMutateThroughTheEntityManagerWhenEntityIsStoredThroughJpa() {

        final String body = backDoor(EnumSet.of(InputAdapterKind.REST), OutputAdapterKind.JPA);

        assertThat(body).contains("emf.createEntityManager()").doesNotContain("Template");
    }

    @Test
    void shouldMutateThroughTheDslAndMoveTheLastModifiedInstantWhenEntityIsAuditableOverJooq() {

        final String body = backDoor(EnumSet.of(InputAdapterKind.REST), OutputAdapterKind.JOOQ,
            PersistenceFlags.of(false, true, false), new LinkSeedShape(true, JOOQ_PACKAGE, false, false));

        assertThat(body).contains(DSL_UPDATE)
            .contains(".set(com.example.jooq.Tables.PARCEL.LAST_MODIFIED_AT, "
                + "java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC))")
            .contains(".where(com.example.jooq.Tables.PARCEL.ID.eq(java.util.UUID.fromString(idPath)))")
            .doesNotContain("emf")
            .doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldNotMoveTheLastModifiedInstantWhenJooqEntityIsNotAuditable() {

        final String body = backDoor(EnumSet.of(InputAdapterKind.REST), OutputAdapterKind.JOOQ,
            PersistenceFlags.of(true, false, false), new LinkSeedShape(true, JOOQ_PACKAGE, false, false));

        assertThat(body).contains(DSL_UPDATE).doesNotContain("LAST_MODIFIED_AT");
    }

    private static String backDoor(final Set<InputAdapterKind> inputs, final OutputAdapterKind output) {

        return backDoor(inputs, output, PersistenceFlags.of(true, false, false),
            new LinkSeedShape(false, JOOQ_PACKAGE, false, false));
    }

    private static String backDoor(
        final Set<InputAdapterKind> inputs, final OutputAdapterKind output, final PersistenceFlags persistence,
        final LinkSeedShape store) {

        final TypeSpec.Builder type = TypeSpec.classBuilder("ParcelFT");

        ConditionalRequestAccessMethods.addAll(type, metadata(new AdapterPlan(inputs, EnumSet.of(output)), persistence),
            flags(), store);

        return type.build().methodSpecs.stream()
            .filter(method -> "mutateAndPersistEntity".equals(method.name))
            .map(MethodSpec::toString)
            .findFirst()
            .orElseThrow();
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan, final PersistenceFlags persistence) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName parcel = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, parcel, parcel)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/parcels")
            .persistence("parcel", SourceKind.RECORD, persistence, InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, false, false),
            ControllerSurfaceFlags.Queries.NONE, ControllerSurfaceFlags.Writes.NONE, ControllerSurfaceFlags.Bulk.NONE,
            new ControllerSurfaceFlags.Contract(false, true, false, false, false),
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }
}
