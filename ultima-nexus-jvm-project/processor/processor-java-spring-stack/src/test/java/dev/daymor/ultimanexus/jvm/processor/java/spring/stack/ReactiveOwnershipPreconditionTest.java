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
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link ReactiveCapabilityPrecondition} accepts every owner a
 * relational backend can narrow on, and rejects only the one it cannot.
 *
 * <p>
 * Split from the sibling suite because row ownership is the one capability in
 * that check which is partly supported: the decision turns on the shape of the
 * declared path rather than on the stack alone.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOwnershipPreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** An owner path reaching past the relationship, which only a join could narrow. */
    private static final String JOINED_OWNER_PATH = "account.username";

    @Test
    @DisplayName("Should accept a scalar owner on a reactive entity")
    void shouldAcceptScalarOwnerOnReactiveEntity() {

        // Arrange — a scalar owner is one column, which Criteria compares without any join.
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(reactivePlan(),
            owning(new OwnershipConfig(true, "ownerId", List.of(), true, "", ""), false), subject(), environment);

        // Assert
        assertThat(supported).as("a scalar owner needs no join and is enforced on the reactive stack").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept a to-one relationship owner on a reactive entity")
    void shouldAcceptRelationshipOwnerOnReactiveEntity() {

        // Arrange — the foreign-key column already holds the owning row's id, so no join is needed.
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(reactivePlan(),
            owning(new OwnershipConfig(true, "account", List.of(), true, "", ""), true), subject(), environment);

        // Assert
        assertThat(supported).as("a relationship owner narrows on its foreign key").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept the id of a to-one relationship owner on a reactive entity")
    void shouldAcceptRelationshipIdPathOnReactiveEntity() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(reactivePlan(),
            owning(new OwnershipConfig(true, "account.id", List.of(), true, "", ""), true), subject(), environment);

        // Assert
        assertThat(supported).as("\"account.id\" is the foreign key, not a joined column").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should reject an owner reached past a relationship on a reactive entity")
    void shouldRejectOwnerReachedPastRelationshipOnReactiveEntity() {

        // Arrange — "account.username" is a column on the related table; narrowing it needs a join
        // the R2DBC adapter never emits, so accepting it would disclose every row.
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(reactivePlan(),
            owning(new OwnershipConfig(true, JOINED_OWNER_PATH, List.of(), true, "", ""), true), subject(),
            environment);

        // Assert
        assertThat(supported).as("an unenforceable owner predicate must fail the build").isFalse();
        assertThat(environment.recorded().errors()).as("the message must name the declaration and the scalar fix")
            .hasSize(1)
            .first()
            .asString()
            .contains(JOINED_OWNER_PATH)
            .contains("never emits")
            .contains("naming the relationship account narrows on its foreign key");
    }

    @Test
    @DisplayName("Should not reject an owner reached past a relationship on a blocking entity")
    void shouldNotRejectRelationshipPathOnBlockingEntity() {

        // Arrange — the JPA specification walks the path through the relationship, so the same
        // declaration is enforceable there.
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(blockingPlan(),
            owning(new OwnershipConfig(true, JOINED_OWNER_PATH, List.of(), true, "", ""), true), subject(),
            environment);

        // Assert
        assertThat(supported).as("the blocking stack walks the owner path").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static ReactiveCapabilityPrecondition.BlockingOnlyCapabilities owning(
        final OwnershipConfig ownership, final boolean ownerIsRelationship) {

        return new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(CachedConfig.disabled(),
            ObservedConfig.disabled(), SecurityConfig.disabled(), ownership, ownerIsRelationship);
    }

    private static AdapterPlan reactivePlan() {

        return planOf(Set.of(InputAdapterKind.REACTIVE_REST), Set.of(OutputAdapterKind.R2DBC));
    }

    private static AdapterPlan blockingPlan() {

        return planOf(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA));
    }

    private static FakeSourceType subject() {

        return FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
    }

    private static AdapterPlan planOf(final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs) {

        return new AdapterPlan(inputs, outputs, EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null,
            null);
    }
}
