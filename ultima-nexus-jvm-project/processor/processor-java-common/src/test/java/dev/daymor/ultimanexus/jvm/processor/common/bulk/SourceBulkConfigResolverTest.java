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

package dev.daymor.ultimanexus.jvm.processor.common.bulk;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code @Bulk} resolver.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceBulkConfigResolverTest {

    /** The {@code @Bulk} annotation FQN. */
    private static final String BULK_FQN = "dev.daymor.ultimanexus.jvm.annotation.Bulk";

    /** The {@code @Queryable} annotation FQN. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The {@code @Relationship} annotation FQN. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The qualified name of the type under resolution. */
    private static final String ORDER_FQN = "com.example.Order";

    /** The operations attribute. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The cascade attribute on a relationship. */
    private static final String CASCADE_ATTR = "cascade";

    /** The orphan-removal attribute on a relationship. */
    private static final String ORPHAN_REMOVAL_ATTR = "orphanRemoval";

    /** The filterable attribute on the query annotation. */
    private static final String FILTERABLE_ATTR = "filterable";

    /** The name of the save-all operation. */
    private static final String SAVE_ALL = "SAVE_ALL";

    /** The name of the unfiltered-delete operation. */
    private static final String DELETE_ALL = "DELETE_ALL";

    /** The name of the filtered-delete operation. */
    private static final String DELETE_FILTERED = "DELETE_FILTERED";

    /** A collection-valued relationship type. */
    private static final String LIST_TYPE = "java.util.List";

    /** A single-valued relationship type. */
    private static final String LINE_TYPE = "com.example.OrderLine";

    /** The relationship property name. */
    private static final String LINES_FIELD = "lines";

    /** The all-or-nothing strategy constant name. */
    private static final String ALL_OR_NOTHING = "ALL_OR_NOTHING";

    /** The enforcing safety-policy constant name. */
    private static final String ENFORCE = "ENFORCE";

    /** The per-request item cap the explicit-attribute probe writes. */
    private static final int CUSTOM_MAX_ITEMS = 250;

    /** The affected-row cap the explicit-attribute probe writes. */
    private static final int CUSTOM_MAX_AFFECTED_ROWS = 5000;

    private static FakeSourceType order(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(ORDER_FQN, SourceShape.RECORD, List.of("id"), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    private static FakeSourceType orderWithRelationship(final FakeSourceProperty relationship) {

        return FakeSourceType.withProperties(ORDER_FQN, SourceShape.RECORD, List.of(relationship), List.of())
            .withAnnotation(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of(SAVE_ALL)));
    }

    private static FakeSourceEnvironment environment() {

        return new FakeSourceEnvironment();
    }

    @Test
    @DisplayName("Should report bulk as disabled when the annotation is absent")
    void shouldReportDisabledWhenAnnotationAbsent() {

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(order(), environment());

        // Assert
        assertThat(config.enabled()).isFalse();
    }

    @Test
    @DisplayName("Should apply the default operation set when the attribute is unwritten")
    void shouldApplyDefaultOperationsWhenAttributeUnwritten() {

        // Arrange
        final FakeSourceType type = order(FakeSourceAnnotation.of(BULK_FQN),
            FakeSourceAnnotation.of(QUERYABLE_FQN).with(FILTERABLE_ATTR, true));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.operations()).contains(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED,
            BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED);
    }

    @Test
    @DisplayName("Should report an error and disable bulk when the operation list is explicitly empty")
    void shouldReportErrorWhenOperationListExplicitlyEmpty() {

        // Arrange
        final FakeSourceType type = order(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of()));
        final FakeSourceEnvironment environment = environment();

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment);

        // Assert
        assertThat(config.enabled()).isFalse();
        assertThat(environment.recorded().errors()).hasSize(1);
    }

    @Test
    @DisplayName("Should read the declared operation subset")
    void shouldReadDeclaredOperationSubset() {

        // Arrange
        final FakeSourceType type = order(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of(SAVE_ALL)));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.operations()).containsExactly(BulkOperation.SAVE_ALL);
    }

    @Test
    @DisplayName("Should report an error when a filtered operation lacks a filterable query surface")
    void shouldReportErrorWhenFilteredOperationLacksFilterableQuery() {

        // Arrange
        final FakeSourceType type
            = order(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of(DELETE_FILTERED)));
        final FakeSourceEnvironment environment = environment();

        // Act
        SourceBulkConfigResolver.resolve(type, environment);

        // Assert
        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(message -> assertThat(message).contains(DELETE_FILTERED));
    }

    @Test
    @DisplayName("Should accept a filtered operation when the entity declares a filterable query surface")
    void shouldAcceptFilteredOperationWhenQueryIsFilterable() {

        // Arrange
        final FakeSourceType type
            = order(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of(DELETE_FILTERED)),
                FakeSourceAnnotation.of(QUERYABLE_FQN).with(FILTERABLE_ATTR, true));
        final FakeSourceEnvironment environment = environment();

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment);

        // Assert
        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(config.operations()).containsExactly(BulkOperation.DELETE_FILTERED);
    }

    @Test
    @DisplayName("Should generate the filtered-delete route for DELETE_ALL and require a filterable query for it")
    void shouldTreatDeleteAllAsTheUnfilteredUseOfTheFilteredDeleteRoute() {

        // Arrange
        final FakeSourceType filterable
            = order(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of(DELETE_ALL)),
                FakeSourceAnnotation.of(QUERYABLE_FQN).with(FILTERABLE_ATTR, true));
        final FakeSourceType notFilterable
            = order(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of(DELETE_ALL)));
        final FakeSourceEnvironment accepted = environment();
        final FakeSourceEnvironment refused = environment();

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(filterable, accepted);
        SourceBulkConfigResolver.resolve(notFilterable, refused);

        // Assert
        assertThat(accepted.recorded().errors()).isEmpty();
        assertThat(config.operations()).containsExactlyInAnyOrder(BulkOperation.DELETE_ALL,
            BulkOperation.DELETE_FILTERED);
        assertThat(refused.recorded().errors()).singleElement()
            .satisfies(message -> assertThat(message).contains(DELETE_FILTERED));
    }

    @Test
    @DisplayName("Should read the declared limits, strategy and safety policies")
    void shouldReadDeclaredLimitsStrategyAndSafety() {

        // Arrange
        final FakeSourceType type = order(FakeSourceAnnotation.of(BULK_FQN)
            .with(OPERATIONS_ATTR, List.of(SAVE_ALL))
            .with("defaultStrategy", ALL_OR_NOTHING)
            .with("maxItemsPerRequest", CUSTOM_MAX_ITEMS)
            .with("maxAffectedRows", CUSTOM_MAX_AFFECTED_ROWS)
            .with("filterRequiredPolicy", ENFORCE)
            .with("idempotencyRequired", ENFORCE)
            .with("dryRunEnabled", false));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.defaultStrategy()).isEqualTo(BulkStrategy.ALL_OR_NOTHING);
        assertThat(config.maxItemsPerRequest()).isEqualTo(CUSTOM_MAX_ITEMS);
        assertThat(config.maxAffectedRows()).isEqualTo(CUSTOM_MAX_AFFECTED_ROWS);
        assertThat(config.safety().filterRequired()).isEqualTo(BulkSafety.ENFORCE);
        assertThat(config.dryRunEnabled()).isFalse();
    }

    @Test
    @DisplayName("Should default the limits and safety policies when unwritten")
    void shouldDefaultLimitsAndSafetyWhenUnwritten() {

        // Arrange
        final FakeSourceType type = order(FakeSourceAnnotation.of(BULK_FQN).with(OPERATIONS_ATTR, List.of(SAVE_ALL)));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.maxItemsPerRequest()).isEqualTo(-1);
        assertThat(config.maxAffectedRows()).isEqualTo(-1);
        assertThat(config.defaultStrategy()).isEqualTo(BulkStrategy.PARTIAL);
        assertThat(config.safety().filterRequired()).isEqualTo(BulkSafety.INHERIT);
        assertThat(config.dryRunEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should detect a cascading relationship from a removing cascade type")
    void shouldDetectCascadingRelationshipFromCascadeType() {

        // Arrange
        final FakeSourceType type = orderWithRelationship(FakeSourceProperty.of(LINES_FIELD, LIST_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(CASCADE_ATTR, List.of("REMOVE"))));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.cascadingRelationships()).isTrue();
    }

    @Test
    @DisplayName("Should detect a cascading relationship from a removing cascade on a singular relationship")
    void shouldDetectCascadingRelationshipFromCascadeOnSingularRelationship() {

        // Arrange
        final FakeSourceType type = orderWithRelationship(FakeSourceProperty.of(LINES_FIELD, LINE_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(CASCADE_ATTR, List.of("ALL"))));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.cascadingRelationships()).isTrue();
    }

    @Test
    @DisplayName("Should report no cascading relationship when the entity declares none")
    void shouldReportNoCascadingRelationshipWhenNoneDeclared() {

        // Arrange
        final FakeSourceType type = orderWithRelationship(FakeSourceProperty.of(LINES_FIELD, LIST_TYPE));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.cascadingRelationships()).isFalse();
    }

    @Test
    @DisplayName("Should detect a cascading relationship from orphan removal on a collection")
    void shouldDetectCascadingRelationshipFromOrphanRemovalOnCollection() {

        // Arrange
        final FakeSourceType type = orderWithRelationship(FakeSourceProperty.of(LINES_FIELD, LIST_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(ORPHAN_REMOVAL_ATTR, true)));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.cascadingRelationships()).isTrue();
    }

    @Test
    @DisplayName("Should not treat orphan removal on a single-valued relationship as cascading")
    void shouldNotTreatOrphanRemovalOnSingleValuedAsCascading() {

        // Arrange
        final FakeSourceType type = orderWithRelationship(FakeSourceProperty.of(LINES_FIELD, LINE_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(ORPHAN_REMOVAL_ATTR, true)));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.cascadingRelationships()).isFalse();
    }

    @Test
    @DisplayName("Should not treat a non-removing cascade type as cascading")
    void shouldNotTreatNonRemovingCascadeAsCascading() {

        // Arrange
        final FakeSourceType type = orderWithRelationship(FakeSourceProperty.of(LINES_FIELD, LIST_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(CASCADE_ATTR, List.of("PERSIST"))));

        // Act
        final BulkConfig config = SourceBulkConfigResolver.resolve(type, environment());

        // Assert
        assertThat(config.cascadingRelationships()).isFalse();
    }
}
