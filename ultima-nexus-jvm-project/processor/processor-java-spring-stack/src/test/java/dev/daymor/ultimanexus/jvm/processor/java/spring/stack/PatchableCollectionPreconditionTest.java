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
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PatchableCollectionPrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchableCollectionPreconditionTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** How a diagnostic names the collection. */
    private static final String TRACKS_OF_ALBUM = "Album.tracks";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Album";

    /** The inverse field the relationship is mapped by. */
    private static final String INVERSE_FIELD = "album";

    /** The UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldRefusePatchableOneToManyOnJdbcWhoseChildrenBelongToTheAggregate() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = PatchableCollectionPrecondition.check(
            metadata(collection(RelationshipDescriptor.Type.ONE_TO_MANY, true), OutputAdapterKind.JDBC), type(),
            environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(TRACKS_OF_ALBUM)
            .contains("aggregate")
            .contains("many-to-many");
    }

    @Test
    void shouldAcceptPatchableManyToManyOnJdbc() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = PatchableCollectionPrecondition.check(
            metadata(collection(RelationshipDescriptor.Type.MANY_TO_MANY, true), OutputAdapterKind.JDBC), type(),
            environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptOneToManyThatIsNotPatchable() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = PatchableCollectionPrecondition.check(
            metadata(collection(RelationshipDescriptor.Type.ONE_TO_MANY, false), OutputAdapterKind.JDBC), type(),
            environment);

        assertThat(ok).isTrue();
    }

    @Test
    void shouldAcceptPatchableOneToManyOnStoresThatKeepChildrenByForeignKey() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        for (final OutputAdapterKind store: List.of(OutputAdapterKind.R2DBC, OutputAdapterKind.JOOQ,
            OutputAdapterKind.JPA)) {

            assertThat(PatchableCollectionPrecondition
                .check(metadata(collection(RelationshipDescriptor.Type.ONE_TO_MANY, true), store), type(), environment))
                .as(store.name())
                .isTrue();
        }
    }

    @Test
    void shouldRefusePatchableCollectionWhoseMembersTheModelCannotRebuildFromAnId() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final DtoTypology single = singleDto(ClassName.get(PACKAGE_NAME, ENTITY_NAME));

        final boolean ok = PatchableCollectionPrecondition.check(
            metadata(collection(RelationshipDescriptor.Type.MANY_TO_MANY, true), OutputAdapterKind.JPA, single), type(),
            environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(TRACKS_OF_ALBUM)
            .contains("builder of Track")
            .contains("@GenerateDto");
    }

    @Test
    void shouldAcceptPatchableCollectionWhenDtosAreSplitButTheEntityStaysTheDomainType() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final DtoTypology single = singleDto(ClassName.get(PACKAGE_NAME, "AlbumEntity"));

        final boolean ok = PatchableCollectionPrecondition.check(
            metadata(collection(RelationshipDescriptor.Type.MANY_TO_MANY, true), OutputAdapterKind.JPA, single), type(),
            environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static DtoTypology singleDto(final ClassName domainType) {

        return DtoTypology.single(ClassName.get(PACKAGE_NAME, "AlbumDto"), domainType,
            ClassName.get(PACKAGE_NAME, "AlbumDtoMapper"), ClassName.get(PACKAGE_NAME, "AlbumEntityMapper"));
    }

    private static FakeSourceType type() {

        return FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of());
    }

    private static PropertyDescriptor collection(final RelationshipDescriptor.Type kind, final boolean patchable) {

        final ClassName target = ClassName.get(PACKAGE_NAME, "Track");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(kind, ClassName.get(PACKAGE_NAME, "TrackEntity"), target, null, null,
                dev.daymor.ultimanexus.jvm.processor.common.InverseReads.NONE, "/tracks"),
            new RelationshipMapping(false, "", INVERSE_FIELD, false, false, List.of()),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(false, false, false, false, false, patchable, true));
        return new PropertyDescriptor("tracks", target, List.of(), false, false, false, relationship);
    }

    private static EntityMetadata metadata(final PropertyDescriptor property, final OutputAdapterKind output) {

        return metadata(property, output, DtoTypology.SAME);
    }

    private static EntityMetadata metadata(
        final PropertyDescriptor property, final OutputAdapterKind output, final DtoTypology typology) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(property), List.of())
            .api(CrudOperationSet.all(), "/albums")
            .persistence(INVERSE_FIELD, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output)))
            .build();
    }
}
