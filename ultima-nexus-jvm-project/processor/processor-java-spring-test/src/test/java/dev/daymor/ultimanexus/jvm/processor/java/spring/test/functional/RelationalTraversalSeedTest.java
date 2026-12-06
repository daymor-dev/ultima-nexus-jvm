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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.RelationshipTraversalAccessMethods.TraversalPlan;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationalTraversalSeed}: the traversal dataset of a JDBC, jOOQ or R2DBC entity is written row
 * by row, the owners reaching the matching leaf through a key, a join row or a child row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalTraversalSeedTest {

    /** The package the probe entities live in. */
    private static final String PACKAGE = "com.example";

    /** The probe owner. */
    private static final String OWNER = "Berth";

    /** The join table. */
    private static final String JOIN_TABLE = "berth_hazard";

    /** The links the collection seed writes. */
    private static final int LINKS = 4;

    /** The child back reference. */
    private static final String BACK_REFERENCE = "berth";

    /** The suffix of a persistence entity. */
    private static final String ENTITY = "Entity";

    /** The owner's relationship field. */
    private static final String FIELD = "hazard";

    /** The suffix of a test-data builder. */
    private static final String BUILDER = "TestDataBuilder";

    /** The probe target. */
    private static final String TARGET = "Hazard";

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "JDBC", "JOOQ", "R2DBC"
    })
    void shouldGiveTwoOwnersTheMatchingLeafAndOneTheOtherThroughTheirKey(final OutputAdapterKind output) {

        // Arrange
        final TraversalPlan plan = plan(output, RelationshipDescriptor.Type.MANY_TO_ONE, false, false);

        // Act
        final String source = RelationalTraversalSeed.method(plan, store(output)).toString();

        // Assert
        assertThat(source).contains("final var targetMatchA =")
            .contains(".name(\"Traversalmatch\")")
            .contains(".name(\"Other\")")
            .doesNotContain("em.persist");

        switch (output) {

            case JDBC -> assertThat(source).contains("AggregateReference.to(targetMatchA.getId())");
            case R2DBC -> assertThat(source).contains(".hazard(targetMatchA).build()");
            default -> assertThat(source).contains("Tables.BERTH.HAZARD_ID, targetMatchA.getId()");
        }
    }

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "JDBC", "JOOQ", "R2DBC"
    })
    void shouldLinkTwoMatchingElementsToOneOwnerThroughTheJoinTable(final OutputAdapterKind output) {

        // Arrange
        final TraversalPlan plan = plan(output, RelationshipDescriptor.Type.MANY_TO_MANY, true, false);

        // Act
        final String source = RelationalTraversalSeed.method(plan, store(output)).toString();

        // Assert
        assertThat(source).contains("final var owner0 =")
            .contains("elementMatchA")
            .contains("elementMatchB")
            .contains(JOIN_TABLE);
        assertThat(source.split(JOIN_TABLE, -1).length - 1).isGreaterThanOrEqualTo(LINKS);
    }

    @Test
    void shouldHangTheChildrenOnTheOwnersWhenTheLeafIsReachedThroughTheInverseSide() {

        // Arrange
        final TraversalPlan plan = plan(OutputAdapterKind.R2DBC, RelationshipDescriptor.Type.ONE_TO_MANY, false, true);

        // Act
        final String source = RelationalTraversalSeed.method(plan, store(OutputAdapterKind.R2DBC)).toString();

        // Assert
        assertThat(source).contains("final var ownerMatchA =").contains(".berth(ownerMatchA).build()");
        assertThat(source.split("\\.berth\\(ownerMatchA\\)", -1).length - 1).isEqualTo(2);
    }

    private static FtStoreSeeding.Store store(final OutputAdapterKind output) {

        final FtStoreSeeding.Kind kind = switch (output) {

            case JDBC -> FtStoreSeeding.Kind.JDBC;
            case R2DBC -> FtStoreSeeding.Kind.R2DBC;
            default -> FtStoreSeeding.Kind.JOOQ;
        };
        return new FtStoreSeeding.Store(kind, PACKAGE + ".jooq", false);
    }

    private static TraversalPlan plan(
        final OutputAdapterKind output, final RelationshipDescriptor.Type type, final boolean collection,
        final boolean inverse) {

        final String mappedBy;

        if (inverse) {

            mappedBy = BACK_REFERENCE;
        } else {

            mappedBy = "";
        }
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE, TARGET + ENTITY), ClassName.get(PACKAGE, TARGET)),
            new RelationshipMapping(inverse, mappedBy, "berths", false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, true, false, true, false, true, true));
        final PropertyDescriptor property = new PropertyDescriptor(FIELD, ClassName.get(PACKAGE, TARGET), List.of(),
            false, false, false, relationship);
        final TypeName idType = TypeName.get(UUID.class);
        final ClassName owner = ClassName.get(PACKAGE, OWNER);
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE, OWNER, owner, ClassName.get(PACKAGE, OWNER + ENTITY))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(property), List.of())
            .api(CrudOperationSet.all(), "/berths")
            .persistence(BACK_REFERENCE, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output)))
            .build();
        return new TraversalPlan("hazard.name", FIELD, "name", ClassName.get(PACKAGE, OWNER + BUILDER), OWNER,
            ClassName.get(PACKAGE, TARGET + BUILDER), TARGET, collection, inverse, mappedBy, metadata, property);
    }

    @Test
    void shouldCountTheOwnersOfHalPageThroughItsMetadata() {

        assertThat(RelationshipTraversalAccessMethods.matchedOwnersPathOverride(true)).singleElement()
            .satisfies(method -> assertThat(method.toString()).contains("matchedOwnersPath()")
                .contains("return \"$.page.totalElements\";"));
    }

    @Test
    void shouldKeepTheContentLengthOfRawPage() {

        assertThat(RelationshipTraversalAccessMethods.matchedOwnersPathOverride(false)).isEmpty();
    }
}
