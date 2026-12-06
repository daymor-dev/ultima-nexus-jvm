/*
 * Copyright (C) 2026 daymor.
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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Spring Data JPA companions of the filter chain ({@code Specifications}, {@code CustomSpecResolver},
 * {@code InverseRegistry}, {@code OnTheFlyFilterSpecBuilderConfig}) are emitted for a JPA entity only, so a JDBC or
 * jOOQ application compiles with no JPA type on its classpath.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("Filter chain companions per store")
class JpaFreeFilterChainTest {

    /** Source package. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The JPA-typed companions. */
    private static final List<String> JPA_ONLY
        = List.of("CompanySpecifications", "CompanyCustomSpecResolver", "CompanyInverseRegistry");

    /** The on-the-fly filter builder configuration, typed on the JPA filter runtime. */
    private static final String ON_THE_FLY = "CompanyOnTheFlyFilterSpecBuilderConfig";

    /** The companions every store keeps. */
    private static final List<String> EVERY_STORE = List.of("CompanyPaths", "CompanyFetchPaths");

    @Test
    @DisplayName("should emit the specification companions for a JPA entity")
    void shouldEmitSpecificationCompanionsWhenTheEntityIsKeptByJpa() {

        assertThat(emittedTypes(OutputAdapterKind.JPA)).containsAll(JPA_ONLY).containsAll(EVERY_STORE);
    }

    @Test
    @DisplayName("should emit no JPA-typed companion for a Spring Data JDBC entity")
    void shouldEmitNoJpaCompanionWhenTheEntityIsKeptByJdbc() {

        assertThat(emittedTypes(OutputAdapterKind.JDBC)).doesNotContainAnyElementsOf(JPA_ONLY)
            .doesNotContain(ON_THE_FLY)
            .containsAll(EVERY_STORE);
    }

    @Test
    @DisplayName("should emit no JPA-typed companion for a jOOQ entity")
    void shouldEmitNoJpaCompanionWhenTheEntityIsKeptByJooq() {

        assertThat(emittedTypes(OutputAdapterKind.JOOQ)).doesNotContainAnyElementsOf(JPA_ONLY)
            .doesNotContain(ON_THE_FLY)
            .containsAll(EVERY_STORE);
    }

    @Test
    @DisplayName("should reference no JPA type in any file generated for a JDBC entity")
    void shouldReferenceNoJpaTypeWhenTheEntityIsKeptByJdbc() {

        final List<JavaFile> files = generate(OutputAdapterKind.JDBC);

        assertThat(files).extracting(Object::toString)
            .noneMatch(source -> source.contains("jakarta.persistence")
                || source.contains("org.springframework.data.jpa")
                || source.contains("org.hibernate"));
    }

    private static List<String> emittedTypes(final OutputAdapterKind store) {

        return generate(store).stream().map(file -> file.typeSpec.name).toList();
    }

    private static List<JavaFile> generate(final OutputAdapterKind store) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();

        return new StackGenerationOrchestrator(new DefaultIdentityMethodBuilder(), "test.Processor")
            .generateAll(metadata);
    }
}
