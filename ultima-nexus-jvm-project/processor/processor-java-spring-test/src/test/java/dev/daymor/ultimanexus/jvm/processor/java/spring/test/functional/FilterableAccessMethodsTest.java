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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FilterableAccessMethods} and {@link FilterableSuiteGates}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilterableAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Sprocket";

    /** The probe entity's REST path. */
    private static final String BASE_PATH = "/sprockets";

    /** The probe entity's table. */
    private static final String TABLE = "sprocket";

    /** The operation of a stack that serves no count. */
    private static final String FIND_ALL = "FIND_ALL";

    /** The filterable {@code String} field. */
    private static final String LABEL = "label";

    @Test
    @DisplayName("Should mix in the count suite when the entity counts by operation")
    void shouldMixInTheCountSuiteWhenEntityCountsByOperation() {

        assertThat(FilterableSuiteGates.interfaces(metadata(CrudOperationSet.all()), flags(), queryConfig()))
            .contains(FtFactSuiteNames.FILTERABLE_COUNT);
    }

    @Test
    @DisplayName("Should mix in no count suite when the entity serves no count")
    void shouldMixInNoCountSuiteWhenEntityServesNoCount() {

        assertThat(FilterableSuiteGates.interfaces(metadata(CrudOperationSet.of(FIND_ALL)), flags(), queryConfig()))
            .doesNotContain(FtFactSuiteNames.FILTERABLE_COUNT);
    }

    @Test
    @DisplayName("Should mix in a suite for each operator the filter field exposes and no other")
    void shouldMixInSuitePerExposedOperator() {

        // Arrange
        final QueryConfig everyOperator = queryConfig(PropertyOperatorCategoriser.EQ, PropertyOperatorCategoriser.NEQ,
            PropertyOperatorCategoriser.STARTS_WITH, PropertyOperatorCategoriser.IN,
            PropertyOperatorCategoriser.I_CONTAINS, PropertyOperatorCategoriser.NOT_CONTAINS);
        final QueryConfig curated
            = queryConfig(PropertyOperatorCategoriser.EQ, PropertyOperatorCategoriser.STARTS_WITH);

        // Act
        final List<ClassName> all
            = FilterableSuiteGates.interfaces(metadata(CrudOperationSet.of(FIND_ALL)), flags(), everyOperator);
        final List<ClassName> narrowed
            = FilterableSuiteGates.interfaces(metadata(CrudOperationSet.of(FIND_ALL)), flags(), curated);

        // Assert
        assertThat(all).containsExactly(FtFactSuiteNames.FILTERABLE_NEQ, FtFactSuiteNames.FILTERABLE_STARTS_WITH,
            FtFactSuiteNames.FILTERABLE_IN, FtFactSuiteNames.FILTERABLE_CASE_INSENSITIVE,
            FtFactSuiteNames.FILTERABLE_NOT_CONTAINS);
        assertThat(narrowed).containsExactly(FtFactSuiteNames.FILTERABLE_STARTS_WITH);
    }

    @Test
    @DisplayName("Should mix in no operator suite for an entity the exact-match suite does not apply to")
    void shouldMixInNothingWhenTheFilterSuiteDoesNotApply() {

        assertThat(FilterableSuiteGates.interfaces(ownedBy(LABEL), flags(), queryConfig())).isEmpty();
    }

    @Test
    void shouldNotAnchorTheSuiteOnTheOwnerOfAnOwnedEntity() {

        final EntityMetadata owned = ownedBy(LABEL);

        assertThat(FilterableAccessMethods.applies(owned, flags(), queryConfig())).isFalse();
        assertThat(FilterableAccessMethods.applies(metadata(CrudOperationSet.all()), flags(), queryConfig())).isTrue();
    }

    private static EntityMetadata ownedBy(final String ownerProperty) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName sprocket = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, sprocket, sprocket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor(LABEL, ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), BASE_PATH)
            .persistence(TABLE, SourceKind.RECORD,
                PersistenceFlags.withOwnership(false, false, false,
                    new OwnershipConfig(true, ownerProperty, List.of(), true, "", "")),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .build();
    }

    private static QueryConfig queryConfig(final String... operators) {

        return QueryConfig.of(PACKAGE, SIMPLE_NAME,
            List.of(new QueryableProperty(LABEL, ClassName.get(String.class), false, Set.of(operators))));
    }

    private static QueryConfig queryConfig() {

        return queryConfig(PropertyOperatorCategoriser.EQ);
    }

    private static EntityMetadata metadata(final CrudOperationSet operations) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName sprocket = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, sprocket, sprocket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor(LABEL, ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(operations, BASE_PATH)
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .build();
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(false, false, true, false),
            new ControllerSurfaceFlags.Queries(true, false, false, false, true), ControllerSurfaceFlags.Writes.NONE,
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }
}
