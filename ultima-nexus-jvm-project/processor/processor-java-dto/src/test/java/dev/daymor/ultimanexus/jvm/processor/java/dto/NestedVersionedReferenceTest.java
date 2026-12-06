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
 * Unit tests for the nested references to versioned entities of {@link MapperInterfaceGenerator}: a mapper that
 * carries a related versioned entity declares the conversion itself so the related version is never an unmapped
 * target.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NestedVersionedReferenceTest {

    /** A literal of the fixture. */
    private static final String EXAMPLE_PACKAGE = "com.example";

    /** A literal of the fixture. */
    private static final String DTO_PACKAGE = "com.example.dto";

    /** A literal of the fixture. */
    private static final String ENTITY_MAPPER = "NoteEntityMapper";

    /** A literal of the fixture. */
    private static final String TO_ENTITY = "toEntity";

    /** A literal of the fixture. */
    private static final String TO_DOMAIN = "toDomain";

    /** A literal of the fixture. */
    private static final String PACKAGE = "com.example.persistence";

    /** A literal of the fixture. */
    private static final String PROCESSOR = "test.P";

    /** The domain type of the owner. */
    private static final ClassName OWNER = ClassName.get(EXAMPLE_PACKAGE, "Note");

    /** The owner's entity. */
    private static final ClassName OWNER_ENTITY = ClassName.get(PACKAGE, "NoteEntity");

    /** The owner's response. */
    private static final ClassName OWNER_RESPONSE = ClassName.get(DTO_PACKAGE, "NoteResponse");

    /** The related versioned model. */
    private static final ClassName RELATED = ClassName.get(EXAMPLE_PACKAGE, "DocketModel");

    /** The related versioned entity. */
    private static final ClassName RELATED_ENTITY = ClassName.get(EXAMPLE_PACKAGE, "DocketEntity");

    /** The related versioned response. */
    private static final ClassName RELATED_RESPONSE = ClassName.get(DTO_PACKAGE, "DocketResponse");

    @Test
    void shouldLeaveTheRelatedVersionOutWhenTheOwnerEntityIsWritten() {

        final String source = new MapperInterfaceGenerator(PACKAGE, ENTITY_MAPPER, OWNER,
            List.of(MapperMethodSpec.of(OWNER_ENTITY, TO_ENTITY, TO_DOMAIN)), PROCESSOR)
            .publishingVersions(publishing(RELATED_ENTITY, NestedVersionedReference.Handling.LEAVE_OUT))
            .generate()
            .toString();

        assertThat(source).contains("DocketEntity toDocketEntity(DocketModel source)")
            .contains("target = \"version\"")
            .contains("ignore = true")
            .doesNotContain("versionOf");
    }

    @Test
    void shouldFillTheRelatedVersionFromTheLedgerWhenTheOwnerResponseIsBuilt() {

        final String source = new MapperInterfaceGenerator(DTO_PACKAGE, "NoteDtoMapper", OWNER,
            List.of(MapperMethodSpec.ofWithIgnoredReverse(OWNER_RESPONSE, "toResponse", TO_DOMAIN, List.of())),
            PROCESSOR).publishingVersions(publishing(RELATED_RESPONSE, NestedVersionedReference.Handling.PUBLISH))
            .generate()
            .toString();

        assertThat(source).contains("DocketResponse toDocketResponse(DocketModel source)")
            .contains("VersionLedger.versionOf(source)");
    }

    @Test
    void shouldDeclareOneConversionWhenSeveralPropertiesReferenceTheSameVersionedType() {

        final NestedVersionedReference reference
            = new NestedVersionedReference(RELATED, RELATED_ENTITY, NestedVersionedReference.Handling.LEAVE_OUT);
        final String source = new MapperInterfaceGenerator(PACKAGE, ENTITY_MAPPER, OWNER,
            List.of(MapperMethodSpec.of(OWNER_ENTITY, TO_ENTITY, TO_DOMAIN)), PROCESSOR)
            .publishingVersions(new VersionPublishing(List.of(), null, List.of(reference, reference)))
            .generate()
            .toString();

        assertThat(source.split("toDocketEntity\\(", -1)).as("one declaration").hasSize(2);
    }

    private static
        VersionPublishing publishing(final ClassName target, final NestedVersionedReference.Handling handling) {

        return new VersionPublishing(List.of(), null, List.of(new NestedVersionedReference(RELATED, target, handling)));
    }

    @Test
    void shouldRecordTheRelatedEntitysVersionAgainstTheModelBuiltFromItWhenTheOwnerEntityIsRead() {

        final String source = new MapperInterfaceGenerator(PACKAGE, ENTITY_MAPPER, OWNER,
            List.of(MapperMethodSpec.of(OWNER_ENTITY, TO_ENTITY, TO_DOMAIN)), PROCESSOR)
            .publishingVersions(new VersionPublishing(List.of(), null,
                List.of(
                    new NestedVersionedReference(RELATED_ENTITY, RELATED, NestedVersionedReference.Handling.RECORD))))
            .generate()
            .toString();

        assertThat(source).contains("@AfterMapping")
            .contains("void recordDocketEntityVersion(DocketEntity source, @MappingTarget DocketModel target)")
            .contains("VersionLedger.record(target, source.getVersion())");
    }
}
