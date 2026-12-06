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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveSoftDeletePrecondition}, which refuses the soft-delete declaration the reactive
 * R2DBC adapter cannot honour and stays inert everywhere else.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSoftDeletePreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** Fragment of the message the store-free rejection carries. */
    private static final String STORE_FREE_MESSAGE = "without an R2DBC store";

    @Test
    void shouldAcceptSoftDeleteOnReactiveR2dbcEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported
            = ReactiveSoftDeletePrecondition.check(r2dbcPlan(), flags(true, false), subject(), environment);

        assertThat(supported).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptSoftDeleteOnOwnedReactiveEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported
            = ReactiveSoftDeletePrecondition.check(r2dbcPlan(), flags(true, true), subject(), environment);

        assertThat(supported).as("the owned delete, restore and trash take the caller's scope").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectSoftDeleteOnReactiveEntityWithoutStore() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported
            = ReactiveSoftDeletePrecondition.check(storeFreePlan(), flags(true, false), subject(), environment);

        assertThat(supported).as("there is no row to flag").isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(STORE_FREE_MESSAGE);
    }

    @Test
    void shouldRejectOnlyTheMissingStoreWhenOwnedAndStoreFree() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        ReactiveSoftDeletePrecondition.check(storeFreePlan(), flags(true, true), subject(), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains(STORE_FREE_MESSAGE);
    }

    @Test
    void shouldStayInertWhenTheEntityDoesNotSoftDelete() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported
            = ReactiveSoftDeletePrecondition.check(r2dbcPlan(), flags(false, true), subject(), environment);

        assertThat(supported).as("an owned reactive entity that does not soft-delete is unaffected").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldStayInertWhenTheEntityIsBlocking() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final AdapterPlan blocking
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);

        final boolean supported
            = ReactiveSoftDeletePrecondition.check(blocking, flags(true, true), subject(), environment);

        assertThat(supported).as("the JPA stack filters and restores by owner").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static AdapterPlan r2dbcPlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
    }

    private static AdapterPlan storeFreePlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST),
            EnumSet.of(OutputAdapterKind.MESSAGING_REACTIVE), EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null);
    }

    private static PersistenceFlags flags(final boolean softDelete, final boolean owned) {

        if (owned) {

            return PersistenceFlags.withOwnership(false, false, softDelete,
                new OwnershipConfig(true, "owner", List.of(), true, "", ""));
        }
        return PersistenceFlags.of(false, false, softDelete);
    }

    private static FakeSourceType subject() {

        return FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
    }
}
