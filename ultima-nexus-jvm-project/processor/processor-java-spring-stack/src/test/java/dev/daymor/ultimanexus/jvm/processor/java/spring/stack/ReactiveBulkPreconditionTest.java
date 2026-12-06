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
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveBulkPrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveBulkPreconditionTest {

    /** The operation every entity exposes. */
    private static final String SAVE = "SAVE";

    /** The read-by-id operation name. */
    private static final String FIND_BY_ID = "FIND_BY_ID";

    @Test
    @DisplayName("Should accept every body-driven operation on a reactive entity exposing the single-row writes")
    void shouldAcceptBodyDrivenOperationsWhenEntityIsReactive() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = ReactiveBulkPrecondition.check(reactivePlan(), CrudOperationSet.all(),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL,
                BulkOperation.DELETE_ALL_BY_ID),
            type(), environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept every predicate-driven operation on a reactive entity exposing what they run over")
    void shouldAcceptFilteredWritesWhenEntityIsReactive() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = ReactiveBulkPrecondition.check(
                reactivePlan(), CrudOperationSet.all(), bulk(BulkOperation.UPDATE_FILTERED,
                    BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED, BulkOperation.DELETE_ALL),
                type(), environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should refuse the predicate-driven writes without the single-row write or the find they run over")
    void shouldRefuseFilteredWritesWithoutWhatTheyRunOver() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = ReactiveBulkPrecondition.check(
            reactivePlan(), CrudOperationSet.of(SAVE, FIND_BY_ID), bulk(BulkOperation.UPDATE_FILTERED,
                BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED, BulkOperation.DELETE_ALL),
            type(), environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("UPDATE_FILTERED")
            .contains("PATCH_FILTERED")
            .contains("DELETE_FILTERED")
            .contains("DELETE_ALL")
            .contains("FIND_ALL");
    }

    @Test
    @DisplayName("Should refuse a bulk operation whose single-row write the reactive entity does not expose")
    void shouldRefuseBulkOperationWithoutItsSingleRowWrite() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = ReactiveBulkPrecondition.check(reactivePlan(), CrudOperationSet.of(SAVE, FIND_BY_ID),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID), type(),
            environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("UPDATE_ALL")
            .contains("DELETE_ALL_BY_ID")
            .contains("UPDATE_BY_ID");
    }

    @Test
    @DisplayName("Should accept every operation on a blocking entity")
    void shouldAcceptEveryOperationWhenEntityIsBlocking() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = ReactiveBulkPrecondition.check(blockingPlan(), CrudOperationSet.of(SAVE),
            bulk(BulkOperation.UPDATE_ALL, BulkOperation.DELETE_FILTERED), type(), environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static BulkConfig bulk(final BulkOperation first, final BulkOperation... rest) {

        return new BulkConfig(EnumSet.of(first, rest), BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(),
            true, false);
    }

    private static AdapterPlan reactivePlan() {

        return planOf(Set.of(InputAdapterKind.REACTIVE_REST), Set.of(OutputAdapterKind.R2DBC));
    }

    private static AdapterPlan blockingPlan() {

        return planOf(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA));
    }

    private static AdapterPlan planOf(final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs) {

        return new AdapterPlan(inputs, outputs, EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null,
            null);
    }

    private static FakeSourceType type() {

        return FakeSourceType.of("com.example.Share", SourceShape.RECORD, List.of(), List.of());
    }
}
