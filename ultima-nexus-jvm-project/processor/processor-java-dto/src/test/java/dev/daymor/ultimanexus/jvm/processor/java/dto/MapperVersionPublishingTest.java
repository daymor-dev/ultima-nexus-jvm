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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the version publishing of {@link MapperInterfaceGenerator}: the entity mapper records the row's
 * version against each domain instance it builds, and the response mapper reads it back.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MapperVersionPublishingTest {

    /** A literal of the fixture. */
    private static final String PERSISTENCE_PACKAGE = "com.example.persistence";

    /** A literal of the fixture. */
    private static final String DTO_PACKAGE = "com.example.dto";

    /** A literal of the fixture. */
    private static final String DTO_MAPPER = "CompanyDtoMapper";

    /** A literal of the fixture. */
    private static final String TO_RESPONSE = "toResponse";

    /** A literal of the fixture. */
    private static final String TO_DOMAIN = "toDomain";

    /** A literal of the fixture. */
    private static final String PROCESSOR = "test.P";

    /** A literal of the fixture. */
    private static final String ENTITY_MAPPER = "CompanyEntityMapper";

    /** A literal of the fixture. */
    private static final String TO_ENTITY = "toEntity";

    /** The domain type. */
    private static final ClassName DOMAIN = ClassName.get("com.example", "Company");

    /** The entity the domain is read from. */
    private static final ClassName ENTITY = ClassName.get(PERSISTENCE_PACKAGE, "CompanyEntity");

    /** The response record. */
    private static final ClassName RESPONSE = ClassName.get(DTO_PACKAGE, "CompanyResponse");

    /** The ledger the version is read from. */
    private static final String LEDGER = "dev.daymor.ultimanexus.jvm.application.contract.readable.VersionLedger";

    @Test
    void shouldFillTheResponseVersionFromTheLedgerByTheInstanceBeingMapped() {

        final String source = new MapperInterfaceGenerator(DTO_PACKAGE, DTO_MAPPER, DOMAIN,
            List.of(MapperMethodSpec.ofWithIgnoredReverse(RESPONSE, TO_RESPONSE, TO_DOMAIN, List.of())), PROCESSOR)
            .publishingVersions(new VersionPublishing(List.of(RESPONSE), null))
            .generate()
            .toString();

        assertThat(source)
            .as("the domain type has no version, so the response reads the one the entity mapper recorded")
            .contains("target = \"version\"")
            .contains("expression = \"java(" + LEDGER + ".versionOf(source))\"");
    }

    @Test
    void shouldLeaveCounterpartsThatPublishNoVersionAlone() {

        final String source = new MapperInterfaceGenerator(DTO_PACKAGE, DTO_MAPPER, DOMAIN,
            List.of(MapperMethodSpec.ofWithIgnoredReverse(RESPONSE, TO_RESPONSE, TO_DOMAIN, List.of())), PROCESSOR)
            .generate()
            .toString();

        assertThat(source).doesNotContain("versionOf");
    }

    @Test
    void shouldRecordTheEntitysVersionAgainstEveryDomainInstanceTheEntityMapperBuilds() {

        final String source = new MapperInterfaceGenerator(PERSISTENCE_PACKAGE, ENTITY_MAPPER, DOMAIN,
            List.of(MapperMethodSpec.of(ENTITY, TO_ENTITY, TO_DOMAIN)), PROCESSOR)
            .publishingVersions(new VersionPublishing(List.of(), ENTITY))
            .generate()
            .toString();

        assertThat(source).contains("@AfterMapping")
            .contains("default void recordVersion(CompanyEntity source, @MappingTarget Company target)")
            .contains("VersionLedger.record(target, source.getVersion())");
    }

    @Test
    void shouldRecordNothingWhenTheEntityPublishesNoVersion() {

        final String source = new MapperInterfaceGenerator(PERSISTENCE_PACKAGE, ENTITY_MAPPER, DOMAIN,
            List.of(MapperMethodSpec.of(ENTITY, TO_ENTITY, TO_DOMAIN)), PROCESSOR)
            .publishingVersions(VersionPublishing.NONE)
            .generate()
            .toString();

        assertThat(source).doesNotContain("recordVersion");
    }
}
