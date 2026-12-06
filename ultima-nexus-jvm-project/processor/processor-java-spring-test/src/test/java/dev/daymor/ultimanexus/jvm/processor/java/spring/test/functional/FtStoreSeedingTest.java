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
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FtStoreSeeding}: a row written behind the application goes through the handle of the store
 * the entity is kept in, and only a JPA entity's suite reaches for the entity manager.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FtStoreSeedingTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The package of the jOOQ code generator's {@code Tables} class. */
    private static final String TABLES_PACKAGE = PACKAGE + ".jooq";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Crate";

    /** The sample row of the probe entity. */
    private static final CodeBlock SAMPLE = CodeBlock.of("CrateTestDataBuilder.aCrate()");

    /** The sample row given the random id the generated create would give it. */
    private static final String WITH_ID
        = "CrateTestDataBuilder.aCrate().toBuilder().id(java.util.UUID.randomUUID())" + ".build()";

    /** What follows the row a suite inserts through a reactive template. */
    private static final String BLOCKED_INSERT = ").block());";

    /** The local variable the written row is held in. */
    private static final String VARIABLE = "entity";

    /** The text naming the JPA entity manager. */
    private static final String ENTITY_MANAGER = "emf";

    @ParameterizedTest
    @CsvSource({
        "JPA, JPA", "JDBC, JDBC", "JOOQ, JOOQ", "R2DBC, R2DBC"
    })
    void shouldWriteThroughTheEntitysOwnStoreWhenTheEntityIsKeptThere(
        final OutputAdapterKind output, final FtStoreSeeding.Kind expected) {

        // Arrange
        final EntityMetadata metadata = metadata(output);

        // Act
        final FtStoreSeeding.Store store = FtStoreSeeding.of(metadata, TABLES_PACKAGE);

        // Assert
        assertThat(store).isEqualTo(new FtStoreSeeding.Store(expected, TABLES_PACKAGE, false));
    }

    @Test
    void shouldPersistEveryRowInOneTransactionWhenTheEntityIsKeptByJpa() {

        // Arrange
        final MethodSpec.Builder method = method();

        // Act
        FtStoreSeeding.storeAll(method, store(FtStoreSeeding.Kind.JPA, false),
            List.of(row(false, false), row(false, false)));

        // Assert
        assertThat(method.build().toString()).contains("try (var em = emf.createEntityManager())")
            .contains("em.persist(CrateTestDataBuilder.aCrate());")
            .contains("em.getTransaction().commit();");
    }

    @Test
    void shouldDeclareThePersistedRowWhenTheEntityIsKeptByJpa() {

        // Arrange
        final MethodSpec.Builder method = method();

        // Act
        FtStoreSeeding.storeAs(method, store(FtStoreSeeding.Kind.JPA, false), VARIABLE, row(false, false));

        // Assert
        assertThat(method.build().toString()).contains("final var entity = CrateTestDataBuilder.aCrate();")
            .contains("em.persist(entity);")
            .doesNotContain("randomUUID");
    }

    @Test
    void shouldInsertThroughTheAggregateTemplateWhenTheEntityIsKeptByJdbc() {

        // Arrange
        final MethodSpec.Builder method = method();

        // Act
        FtStoreSeeding.storeAs(method, store(FtStoreSeeding.Kind.JDBC, false), VARIABLE, row(false, false));

        // Assert
        assertThat(method.build().toString()).contains("final var entity = jdbcTemplate.insert(" + WITH_ID + ");")
            .doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldConfineTheInsertToTheSuitesTenantWhenTheJdbcSuiteRunsAsOne() {

        // Arrange
        final MethodSpec.Builder method = method();

        // Act
        FtStoreSeeding.storeAll(method, store(FtStoreSeeding.Kind.JDBC, true), List.of(row(false, true)));

        // Assert
        assertThat(method.build().toString()).contains(
            "dev.daymor.ultimanexus.jvm.infrastructure.jdbc.JdbcTenancy.of(tenantContext).confine(jdbcTemplate)"
                + ".insert("
                + WITH_ID
                + ");");
    }

    @Test
    void shouldWriteTheRowLiveForTheSuitesTenantWhenTheJooqTableSoftDeletesAndIsTenantScoped() {

        // Arrange
        final MethodSpec.Builder method = method();

        // Act
        FtStoreSeeding.storeAs(method, store(FtStoreSeeding.Kind.JOOQ, true), VARIABLE, row(true, true));

        // Assert
        assertThat(method.build().toString()).contains("final var entity = " + WITH_ID + ";")
            .contains("dsl.insertInto(com.example.jooq.Tables.CRATE)"
                + ".set(dsl.newRecord(com.example.jooq.Tables.CRATE, entity))"
                + ".set(com.example.jooq.Tables.CRATE.DELETED, false)"
                + ".set(com.example.jooq.Tables.CRATE.TENANT_ID, testTenant()).execute();")
            .doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldInsertThroughTheEntityTemplateWhenTheEntityIsKeptByR2dbc() {

        // Arrange
        final MethodSpec.Builder method = method();

        // Act
        FtStoreSeeding.storeAll(method, store(FtStoreSeeding.Kind.R2DBC, false), List.of(row(false, false)));

        // Assert
        assertThat(method.build().toString())
            .contains("java.util.Objects.requireNonNull(r2dbcTemplate.insert(" + WITH_ID + BLOCKED_INSERT)
            .doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldConfineTheInsertToTheSuitesTenantWhenTheR2dbcSuiteRunsAsOne() {

        // Arrange
        final MethodSpec.Builder method = method();

        // Act
        FtStoreSeeding.storeAll(method, store(FtStoreSeeding.Kind.R2DBC, true), List.of(row(false, true)));

        // Assert
        assertThat(method.build().toString()).contains("java.util.Objects.requireNonNull("
            + "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.R2dbcTenancy.rowLevel(tenantContext)"
            + ".confine(r2dbcTemplate).insert("
            + WITH_ID
            + BLOCKED_INSERT);
    }

    private static MethodSpec.Builder method() {

        return MethodSpec.methodBuilder("seed").addModifiers(Modifier.PUBLIC);
    }

    private static FtStoreSeeding.Store store(final FtStoreSeeding.Kind kind, final boolean tenantBound) {

        return new FtStoreSeeding.Store(kind, TABLES_PACKAGE, tenantBound);
    }

    private static FtStoreSeeding.Row row(final boolean softDeleting, final boolean tenantScoped) {

        return new FtStoreSeeding.Row(SAMPLE, SIMPLE_NAME, softDeleting, tenantScoped, true);
    }

    private static EntityMetadata metadata(final OutputAdapterKind output) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName crate = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, crate, crate)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/crates")
            .persistence("crate", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output)))
            .build();
    }
}
