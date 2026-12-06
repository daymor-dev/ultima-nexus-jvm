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
import java.util.stream.Stream;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link OwnershipStorePrecondition} refuses {@code @OwnedBy} wherever
 * the generated code would accept it and never narrow a row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipStorePreconditionTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The owned entity's simple name. */
    private static final String NOTE_NAME = "Note";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The related type the relationship fixtures point at. */
    private static final String TAG_NAME = "Tag";

    /** The to-many relationship property. */
    private static final String TAGS = "tags";

    /** The diagnostic naming an owned relationship target. */
    private static final String OWNED_TARGET = "Tag, which declares @OwnedBy";

    @Test
    void shouldAcceptOwnedEntityStoredWithJpaThroughGeneratedDto() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(note(OutputAdapterKind.JPA, withDto()), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptOwnedEntityStoredWithR2dbc() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(note(OutputAdapterKind.R2DBC, DtoTypology.SAME), environment)).isTrue();
    }

    @Test
    void shouldAcceptOwnedEntityStoredWithJdbc() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(note(OutputAdapterKind.JDBC, DtoTypology.SAME), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptOwnedEntityStoredWithJooq() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(note(OutputAdapterKind.JOOQ, withDto()), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    // The JDBC and jOOQ adapters compare the owner against a column of the entity's own table, so a
    // relationship owner would be compared against nothing they narrow by.
    @Test
    void shouldRefuseRelationshipOwnerOnJdbc() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PropertyDescriptor owner = relationship(OWNER, RelationshipDescriptor.Type.MANY_TO_ONE, false, false);

        assertThat(check(entity(OutputAdapterKind.JDBC, true, owner), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("names a relationship");
    }

    @Test
    void shouldRefuseOwnedJooqEntityDeclaringToManyRelationship() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PropertyDescriptor tags = relationship(TAGS, RelationshipDescriptor.Type.MANY_TO_MANY, false, false);

        assertThat(check(entity(OutputAdapterKind.JOOQ, true, stringOwner(), tags), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("'" + TAGS + "'");
    }

    // A surface that reads or links the related row by id alone is a way round the target's narrowing.
    @Test
    void shouldRefuseJdbcEntityReadingAnOwnedTypeById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PropertyDescriptor tag = relationship("tag", RelationshipDescriptor.Type.MANY_TO_ONE, true, true);

        assertThat(check(entity(OutputAdapterKind.JDBC, false, stringOwner(), tag), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(OWNED_TARGET);
    }

    @Test
    void shouldRefuseJdbcEntityLinkingToManyOwnedRows() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PropertyDescriptor tags = relationship(TAGS, RelationshipDescriptor.Type.MANY_TO_MANY, true, false);

        assertThat(check(entity(OutputAdapterKind.JDBC, false, stringOwner(), tags), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(OWNED_TARGET);
    }

    // A plain to-one reference is stored as an identifier, and every write checks that the caller may read the row.
    @Test
    void shouldAcceptSqlEntityPointingAtOwnedTypeWithPlainReference() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PropertyDescriptor tag = relationship("tag", RelationshipDescriptor.Type.MANY_TO_ONE, true, false);

        assertThat(Stream.of(OutputAdapterKind.JDBC, OutputAdapterKind.JOOQ)
            .map(store -> check(entity(store, true, stringOwner(), tag), environment))).containsOnly(true);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptJdbcEntityRelatingToUnownedType() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PropertyDescriptor tag = relationship("tag", RelationshipDescriptor.Type.MANY_TO_ONE, false, false);

        assertThat(check(entity(OutputAdapterKind.JDBC, true, stringOwner(), tag), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseOwnedJpaEntityWithoutGeneratedDto() {

        // Its repository would be the output port, reaching every row by id.
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(note(OutputAdapterKind.JPA, DtoTypology.SAME), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@GenerateDto");
    }

    @Test
    void shouldNotMentionBulkWhenOwnedJpaEntityIsAccepted() {

        // Bulk writes on an owned entity are narrowed item by item, so no store check concerns them.
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(note(OutputAdapterKind.JPA, withDto()), environment)).isTrue();
        assertThat(environment.recorded().errors()).noneMatch(error -> error.contains("@Bulk"));
    }

    private static boolean check(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return OwnershipStorePrecondition.check(metadata,
            FakeSourceType.of(PACKAGE + '.' + NOTE_NAME, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static DtoTypology withDto() {

        return DtoTypology.single(ClassName.get(PACKAGE, "NoteDto"), ClassName.get(PACKAGE, NOTE_NAME),
            ClassName.get(PACKAGE, "NoteDtoMapper"), ClassName.get(PACKAGE, "NoteEntityMapper"));
    }

    private static EntityMetadata entity(
        final OutputAdapterKind store, final boolean owned, final PropertyDescriptor... properties) {

        final OwnershipConfig ownership;

        if (owned) {

            ownership = ownedByOwner();
        } else {

            ownership = OwnershipConfig.none();
        }
        return build(store, DtoTypology.SAME, ownership, List.of(properties));
    }

    private static PropertyDescriptor stringOwner() {

        return new PropertyDescriptor(OWNER, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    private static PropertyDescriptor relationship(
        final String name, final RelationshipDescriptor.Type type, final boolean ownedTarget, final boolean find) {

        final ClassName target = ClassName.get(PACKAGE, TAG_NAME);
        final RelationshipDescriptor simple
            = RelationshipDescriptor.simple(type, ClassName.get(PACKAGE, "TagEntity"), target, "");
        final RelationshipDescriptor plain = new RelationshipDescriptor(simple.kind(), simple.mapping(),
            simple.persistence(), new RelationshipCodegen(find, false, false, false, false, false, true));
        final RelationshipDescriptor relationship;

        if (ownedTarget) {

            relationship = plain.withTargetAccess(new TargetAccess(TAG_NAME, OWNER, "", List.of(), false));
        } else {

            relationship = plain;
        }
        return new PropertyDescriptor(name, target, List.of(), false, false, false, relationship);
    }

    private static EntityMetadata note(final OutputAdapterKind store, final DtoTypology typology) {

        return build(store, typology, ownedByOwner(), List.of(stringOwner()));
    }

    private static OwnershipConfig ownedByOwner() {

        return new OwnershipConfig(true, OWNER, List.of(), true, "", "");
    }

    private static EntityMetadata build(
        final OutputAdapterKind store, final DtoTypology typology, final OwnershipConfig ownership,
        final List<PropertyDescriptor> properties) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final InputAdapterKind input;

        if (store == OutputAdapterKind.R2DBC) {

            input = InputAdapterKind.REACTIVE_REST;
        } else {

            input = InputAdapterKind.REST;
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, NOTE_NAME, ClassName.get(PACKAGE, NOTE_NAME), ClassName.get(PACKAGE, "NoteEntity"),
                typology)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/notes")
            .persistence("note", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(properties, List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(input), EnumSet.of(store)))
            .build();
    }
}
