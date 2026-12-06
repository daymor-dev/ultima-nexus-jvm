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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the seeds the relationship suites write into a relational store: the HATEOAS relationship link and
 * the relationship patch suites seed a to-one reference, a join-table row or a child row through the store the entity
 * is kept in, and the cleanup empties the related tables the seed filled.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalSeedSuitesTest {

    /** The package the probe entities live in. */
    private static final String PACKAGE = "com.example";

    /** The probe owner's simple name. */
    private static final String OWNER = "Berth";

    /** The probe target's simple name. */
    private static final String TARGET = "Hazard";

    /** The name of the owner's collection relationship. */
    private static final String HAZARDS = "hazards";

    /** The probe class name. */
    private static final String PROBE = "Probe";

    /** The to-one field of the owner. */
    private static final String DEPOT = "depot";

    /** The back-reference field of the child. */
    private static final String BERTH = "berth";

    /** The suffix of a persistence entity. */
    private static final String ENTITY = "Entity";

    /** The join row the many-to-many seed inserts. */
    private static final String JOIN_INSERT = "INSERT INTO berth_hazard (berth_id, hazard_id) VALUES (:owner, :target)";

    /** The join-row count the many-to-many reads back. */
    private static final String JOIN_COUNT = "SELECT COUNT(*) FROM berth_hazard WHERE berth_id = :owner";

    /** The child count the inverse collection reads back. */
    private static final String CHILD_COUNT = "SELECT COUNT(*) FROM hazard WHERE berth_id = :owner";

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "JPA", "JDBC", "JOOQ", "R2DBC"
    })
    void shouldSeedTheLinkedTargetBeforeTheOwnerThroughTheEntitysOwnStore(final OutputAdapterKind output) {

        // Arrange
        final TypeSpec.Builder type = TypeSpec.classBuilder(PROBE);
        final EntityMetadata metadata
            = metadata(output, relationship(RelationshipDescriptor.Type.MANY_TO_ONE, ""), DEPOT);

        // Act
        HateoasRelationshipLinkAccessMethods.addAll(type, metadata, flags(),
            new HateoasRelationshipLinkPlan(DEPOT, ClassName.get(PACKAGE, TARGET), "/hazards/"), store(output));

        // Assert
        final String source = type.build().toString();
        assertThat(source).contains("seedOwnerWithRelationship")
            .contains("seedOwnerWithoutRelationshipReturningIdPath");

        switch (output) {

            case JPA -> assertThat(source).contains("em.persist(target)").contains(".depot(target)");
            case JDBC -> assertThat(source).contains("jdbcTemplate.insert(")
                .contains(".depot(org.springframework.data.jdbc.core.mapping.AggregateReference.to(target.getId()))");
            case R2DBC -> assertThat(source).contains("r2dbcTemplate.insert(").contains(".depot(target).build()");
            default -> assertThat(source).contains("dsl.insertInto(")
                .contains(".set(com.example.jooq.Tables.BERTH.DEPOT_ID, target.getId())");
        }
    }

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "JDBC", "JOOQ", "R2DBC"
    })
    void shouldInsertTheJoinRowAndCountItWhenTheCollectionLinksManyRows(final OutputAdapterKind output) {

        // Arrange
        final TypeSpec.Builder type = TypeSpec.classBuilder(PROBE);
        final EntityMetadata metadata
            = metadata(output, collection(RelationshipDescriptor.Type.MANY_TO_MANY, ""), HAZARDS);

        // Act
        RelationshipPatchAccessMethods.addAll(type, metadata, patchFlags(), store(output));

        // Assert
        final String source = type.build().toString();
        assertThat(source).contains("seedPatchableOwnerWithLinks").contains("countLinkedTargets");
        assertThat(source).doesNotContain("EntityManager").doesNotContain("em.persist");

        switch (output) {

            case JDBC
                -> assertThat(source).contains("jdbcOperations.update(\"" + JOIN_INSERT + "\"").contains(JOIN_COUNT);
            case R2DBC
                -> assertThat(source).contains("getDatabaseClient().sql(\"" + JOIN_INSERT + "\")").contains(JOIN_COUNT);
            default -> assertThat(source).contains("org.jooq.impl.DSL.table(org.jooq.impl.DSL.name(\"berth_hazard\"))")
                .contains("org.jooq.impl.DSL.field(org.jooq.impl.DSL.name(\"berth_id\"), java.util.UUID.class)")
                .contains("dsl.fetchCount(");
        }
    }

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "JOOQ", "R2DBC"
    })
    void shouldHangTheChildrenOnTheOwnerWhenTheCollectionIsAnInverseOneToMany(final OutputAdapterKind output) {

        // Arrange
        final TypeSpec.Builder type = TypeSpec.classBuilder(PROBE);
        final EntityMetadata metadata
            = metadata(output, collection(RelationshipDescriptor.Type.ONE_TO_MANY, BERTH), HAZARDS);

        // Act
        RelationshipPatchAccessMethods.addAll(type, metadata, patchFlags(), store(output));

        // Assert
        final String source = type.build().toString();

        if (output == OutputAdapterKind.R2DBC) {

            assertThat(source).contains(".berth(owner).build()").contains(CHILD_COUNT);
        } else {

            assertThat(source).contains(".set(com.example.jooq.Tables.HAZARD.BERTH_ID, owner.getId())")
                .contains("org.jooq.impl.DSL.name(\"hazard\")");
        }
    }

    @Test
    void shouldNotPatchAnAggregateOwnedOneToManyOnJdbc() {

        // Arrange
        final EntityMetadata metadata
            = metadata(OutputAdapterKind.JDBC, collection(RelationshipDescriptor.Type.ONE_TO_MANY, BERTH), HAZARDS);

        // Act
        final boolean applies = RelationshipPatchAccessMethods.applies(metadata, patchFlags());

        // Assert
        assertThat(applies).isFalse();
    }

    @Test
    void shouldEmptyTheChildrenBeforeTheOwnerAndTheTargetsAfterItWhenRelatedRowsAreSeeded() {

        // Arrange
        final EntityMetadata children
            = metadata(OutputAdapterKind.JDBC, collection(RelationshipDescriptor.Type.ONE_TO_MANY, BERTH), HAZARDS);
        final EntityMetadata targets
            = metadata(OutputAdapterKind.R2DBC, relationship(RelationshipDescriptor.Type.MANY_TO_ONE, ""), DEPOT);

        // Act
        final String childFirst = FtStoreCleanup.relatedStoreAccessMethod(children, PACKAGE).toString();
        final String targetLast = FtStoreCleanup.relatedStoreAccessMethod(targets, PACKAGE).toString();
        final String plain = FtStoreCleanup.storeAccessMethod(targets, PACKAGE).toString();

        // Assert
        assertThat(childFirst.indexOf("deleteAll(com.example.HazardEntity.class)")).isPositive()
            .isLessThan(childFirst.indexOf("deleteAll(com.example.BerthEntity.class)"));
        assertThat(targetLast.indexOf("delete(com.example.BerthEntity.class)")).isPositive()
            .isLessThan(targetLast.indexOf("delete(com.example.HazardEntity.class)"));
        assertThat(plain).doesNotContain("HazardEntity");
    }

    @Test
    void shouldNameTheJoinTableAfterTheDeclaringSideWhenTheManyToManyIsTheInverseSide() {

        // Arrange
        final EntityMetadata owner
            = metadata(OutputAdapterKind.JDBC, collection(RelationshipDescriptor.Type.MANY_TO_MANY, HAZARDS), HAZARDS);
        final RelationshipDescriptor inverse = owner.properties().get(0).relationship();

        // Act
        final FtRelationSeeding.Links links = FtRelationSeeding.Links.joinTable(owner, inverse);

        // Assert
        assertThat(links)
            .isEqualTo(new FtRelationSeeding.Links("hazard_berth", "berth_id", "hazard_id", ClassName.get(UUID.class)));
    }

    private static FtStoreSeeding.Store store(final OutputAdapterKind output) {

        final FtStoreSeeding.Kind kind = switch (output) {

            case JDBC -> FtStoreSeeding.Kind.JDBC;
            case JOOQ -> FtStoreSeeding.Kind.JOOQ;
            case R2DBC -> FtStoreSeeding.Kind.R2DBC;
            default -> FtStoreSeeding.Kind.JPA;
        };
        return new FtStoreSeeding.Store(kind, PACKAGE + ".jooq", false);
    }

    private static RelationshipDescriptor relationship(final RelationshipDescriptor.Type type, final String mappedBy) {

        return new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE, TARGET + ENTITY), ClassName.get(PACKAGE, TARGET)),
            new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, "berths", false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, true, false, true, false, true, true));
    }

    private static RelationshipDescriptor collection(final RelationshipDescriptor.Type type, final String mappedBy) {

        return relationship(type, mappedBy);
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, false),
            new ControllerSurfaceFlags.Queries(false, false, false, false, true), ControllerSurfaceFlags.Writes.NONE,
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            new ControllerSurfaceFlags.Behaviour(false, false, true, false, false),
            new ControllerSurfaceFlags.Classpath(false, true, false, null));
    }

    private static ControllerSurfaceFlags patchFlags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, false),
            ControllerSurfaceFlags.Queries.NONE, new ControllerSurfaceFlags.Writes(true, true, true, false, false),
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }

    private static EntityMetadata metadata(
        final OutputAdapterKind output, final RelationshipDescriptor relationship, final String field) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName owner = ClassName.get(PACKAGE, OWNER);

        return EntityMetadata.builder()
            .naming(PACKAGE, OWNER, owner, ClassName.get(PACKAGE, OWNER + ENTITY))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(new PropertyDescriptor(field, ClassName.get(PACKAGE, TARGET), List.of(), false,
                false, false, relationship)), List.of())
            .api(CrudOperationSet.all(), "/berths")
            .persistence(BERTH, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output)))
            .build();
    }
}
