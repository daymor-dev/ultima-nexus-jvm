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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoMembershipResolver;
import dev.daymor.ultimanexus.jvm.processor.java.dto.DtoRecordGenerator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the multiplatform request and response bodies.
 *
 * <p>
 * Split from the rest of the multiplatform generator tests because they cover a
 * different generator, and because the class they came from had reached the
 * method ceiling.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpDtoGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST route. */
    private static final String PATH = "companies";

    /** The entity's id type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The name field. */
    private static final String NAME_FIELD = "name";

    /** A related entity's simple name. */
    private static final String ALBUM_NAME = "Album";

    /** The entity type of the to-one relationship. */
    private static final String ALBUM_ENTITY = "AlbumEntity";

    /** The related type of the to-many relationship. */
    private static final String TAG_NAME = "Tag";

    /** The entity type of the to-many relationship. */
    private static final String TAG_ENTITY = "TagEntity";

    /** The to-one relationship property. */
    private static final String ALBUM_FIELD = "album";

    /** The to-many relationship property, which neither record carries. */
    private static final String TAGS_FIELD = "tags";

    /** The enum-typed property. */
    private static final String STATUS_FIELD = "status";

    /** The temporal property. */
    private static final String CREATED_AT_FIELD = "createdAt";

    /** A `val name:` component of the generated Kotlin record. */
    private static final Pattern KOTLIN_COMPONENT = Pattern.compile("val (\\w+):");

    /** A `Type name,` component of the generated Java record header. */
    private static final Pattern JAVA_COMPONENT
        = Pattern.compile("^\\s+[\\w.<>, ?\\[\\]]+? (\\w+),?$", Pattern.MULTILINE);

    @Test
    void shouldEmitTheBodiesAsMultiplatformKotlinBecauseTheJvmDtoIsUnreachable() {

        final String source = generatorFor(metadata()).generate();

        assertThat(source).as("the JVM DTOs are Java in a module the multiplatform compiler never sees")
            .contains("@Serializable")
            .contains("public data class CompanyEntity(");
    }

    @Test
    void shouldSeparateTheImportsFromTheFirstBodyByOneBlankLine() {

        final String source = generatorFor(metadata()).generate();

        assertThat(source).contains("import kotlinx.serialization.Serializable\n\n/**").doesNotContain("\n\n\n");
    }

    @Test
    void shouldEmitTheSharedBodyTypeOnlyOnceSoTheGeneratedFileCompiles() {

        final String source = generatorFor(metadata()).generate();

        assertThat(source.split("public data class CompanyEntity\\(", -1))
            .as("an entity with no dedicated write shape answers one type for read, write and patch")
            .hasSize(2);
    }

    @Test
    void shouldCarryNoJvmOnlyAnnotationOnTheMultiplatformBodies() {

        final String source = generatorFor(metadata()).generate();

        assertThat(source).as("Jakarta and Swagger do not exist off the JVM")
            .doesNotContain("jakarta")
            .doesNotContain("Schema");
    }

    @Test
    void shouldCarryOnlyTheMembersTheServerRecordHas() {

        final RelationshipDescriptor album = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
            ClassName.get(PACKAGE_NAME, ALBUM_ENTITY), ClassName.get(PACKAGE_NAME, ALBUM_NAME), "");
        final RelationshipDescriptor tags = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
            ClassName.get(PACKAGE_NAME, TAG_ENTITY), ClassName.get(PACKAGE_NAME, TAG_NAME), "");
        final List<PropertyDescriptor> properties = List.of(
            new PropertyDescriptor(NAME_FIELD, ClassName.get(String.class), List.of(), false, false, false, null),
            new PropertyDescriptor(ALBUM_FIELD, ClassName.get(PACKAGE_NAME, ALBUM_NAME), List.of(), false, false, false,
                album),
            new PropertyDescriptor(TAGS_FIELD, ClassName.get(PACKAGE_NAME, TAG_NAME), List.of(), false, false, false,
                tags));

        final String source = generatorFor(metadata(properties)).generate();

        // A to-one reference stays in the body, carried as a reference: a bare id could neither be
        // sent nor decoded, and the related type may have no multiplatform peer to name.
        assertThat(source).contains("val album: dev.daymor.ultimanexus.kmp.client.KmpReference? = null,")
            .doesNotContain("val album: String?");
        // A to-many association is entity-only — served through its own sub-resource, never inlined —
        // so the server record has no such member. Emitting one anyway produced a field the converter
        // dropped on write and that decoded to null on read forever.
        assertThat(source).as("the Kotlin record is a projection of the Java one, not a second walk")
            .doesNotContain("val tags:");
    }

    @Test
    void shouldDefaultEveryPropertyToNullSoPartialBodiesStillDecode() {

        final String source = generatorFor(metadata()).generate();

        assertThat(source).as("a backend adding or omitting a field must not break a deployed client")
            .contains("val name: String? = null,");
    }

    @Test
    void shouldGiveTheSharedBodyAnIdBecauseTheResponseIsRenderedFirst() {

        final String source = generatorFor(metadata()).generate();

        assertThat(source).as("a read has to carry the identity the write does not supply").contains("val id:");
    }

    // The structural check the other tests cannot make: they assert what the Kotlin record should
    // contain, which is a second hand-written answer that can drift with the Java one. This generates
    // BOTH records from the same membership and compares the component NAMES, so a property the server
    // record starts or stops carrying fails here instead of silently producing a Kotlin field the
    // converter drops on write and that decodes to null on read for ever.
    @Test
    void shouldCarryExactlyTheComponentsTheServerResponseRecordCarries() {

        final EntityMetadata metadata = metadata(mixedProperties());
        final DtoMembership membership = membershipOf(metadata);

        final Set<String> kotlin = kotlinComponentsOf(new KmpDtoGenerator(metadata, membership).generate());
        final Set<String> java = javaComponentsOf(
            new DtoRecordGenerator(PACKAGE_NAME, ENTITY_NAME + "Response", DtoMembershipPlan.propertiesWithId(metadata),
                membership, DtoTarget.RESPONSE, "test.Processor", List.of()).renderSource());

        // Asserted non-empty first: two empty sets are equal, so a broken extractor would make this
        // test pass while comparing nothing at all.
        assertThat(kotlin).isNotEmpty().contains("id", NAME_FIELD, ALBUM_FIELD, STATUS_FIELD, CREATED_AT_FIELD);
        assertThat(kotlin)
            .as("the multiplatform record is a projection of the server record, not a second walk of the entity")
            .isEqualTo(java);
    }

    // One property of each shape the parity has ever broken on: a scalar, a to-one relationship, a
    // to-many (entity-only, so neither record carries it), an enum and a temporal.
    private static List<PropertyDescriptor> mixedProperties() {

        final RelationshipDescriptor album = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
            ClassName.get(PACKAGE_NAME, ALBUM_ENTITY), ClassName.get(PACKAGE_NAME, ALBUM_NAME), "");
        final RelationshipDescriptor tags = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
            ClassName.get(PACKAGE_NAME, TAG_ENTITY), ClassName.get(PACKAGE_NAME, TAG_NAME), "");
        return List.of(
            new PropertyDescriptor(NAME_FIELD, ClassName.get(String.class), List.of(), false, false, false, null),
            new PropertyDescriptor(ALBUM_FIELD, ClassName.get(PACKAGE_NAME, ALBUM_NAME), List.of(), false, false, false,
                album),
            new PropertyDescriptor(TAGS_FIELD, ClassName.get(PACKAGE_NAME, TAG_NAME), List.of(), false, false, false,
                tags),
            new PropertyDescriptor(STATUS_FIELD, ClassName.get(PACKAGE_NAME, "Status"), List.of(), false, false, false,
                null),
            new PropertyDescriptor(CREATED_AT_FIELD, ClassName.get("java.time", "Instant"), List.of(), false, false,
                false, null));
    }

    private static DtoMembership membershipOf(final EntityMetadata metadata) {

        return DtoMembershipResolver.resolve(DtoMembershipPlan.propertiesWithId(metadata), DtoMembershipPlan.ID_FIELD,
            Set.of(), Map.of(), DtoConfig.DEFAULT, DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
            DtoMembershipResolver.Reporting.none());
    }

    private static Set<String> kotlinComponentsOf(final String source) {

        return KOTLIN_COMPONENT.matcher(source).results().map(result -> result.group(1)).collect(Collectors.toSet());
    }

    private static Set<String> javaComponentsOf(final String source) {

        final int open = source.indexOf('(', source.indexOf("public record "));
        final String header = source.substring(open, source.indexOf(") {", open));
        return JAVA_COMPONENT.matcher(header).results().map(result -> result.group(1)).collect(Collectors.toSet());
    }

    private static KmpDtoGenerator generatorFor(final EntityMetadata metadata) {

        // Resolved through the same plan the server records use, which is the point: the test would
        // not catch a divergence if it built its own answer here.
        return new KmpDtoGenerator(metadata,
            DtoMembershipResolver.resolve(DtoMembershipPlan.propertiesWithId(metadata), DtoMembershipPlan.ID_FIELD,
                Set.of(), Map.of(), DtoConfig.DEFAULT, DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
                DtoMembershipResolver.Reporting.none()));
    }

    private static EntityMetadata metadata() {

        return metadata(List
            .of(new PropertyDescriptor(NAME_FIELD, ClassName.get(String.class), List.of(), false, false, false, null)));
    }

    private static EntityMetadata metadata(final List<PropertyDescriptor> properties) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
