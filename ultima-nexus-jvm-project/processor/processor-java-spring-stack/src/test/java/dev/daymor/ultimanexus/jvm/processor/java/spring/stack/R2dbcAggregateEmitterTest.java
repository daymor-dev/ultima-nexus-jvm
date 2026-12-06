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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link R2dbcAggregateEmitter}, through the R2DBC output adapter
 * it contributes the grouped aggregate surface to.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcAggregateEmitterTest {

    /** The executor field the adapter holds when the surface is enabled. */
    private static final String EXECUTOR_FIELD = "aggregateExecutor";

    /** The unowned aggregate port the composed port interface extends. */
    private static final String UNOWNED_PORT = "ReactiveOutputPortAggregateFiltered<UUID>";

    @Test
    void shouldExtendAggregatePortWhenAggregateEnabled() {

        final String code = R2dbcAdapterFixtures.generateAggregated();

        assertThat(code).contains(UNOWNED_PORT);
    }

    @Test
    void shouldBindExecutorToTemplateWhenAggregateEnabled() {

        final String code = R2dbcAdapterFixtures.generateAggregated();

        assertThat(code).contains("private final R2dbcAggregateExecutor<AccountEntity> aggregateExecutor;")
            .contains("this.aggregateExecutor = new R2dbcAggregateExecutor<>(template, AccountEntity.class);");
    }

    @Test
    void shouldDelegateAggregateToExecutorWhenEntityIsUnowned() {

        final String code = R2dbcAdapterFixtures.generateAggregated();

        assertThat(code).contains("Flow.Publisher<Map<String, @Nullable Object>> aggregate(")
            .contains("aggregate(final AggregateRequest aggregate,")
            .contains("return ReactorFlow.toFlow(aggregateExecutor.aggregate(aggregate, filter));");
    }

    @Test
    void shouldExtendOwnedAggregatePortWhenEntityIsOwned() {

        final String code = R2dbcAdapterFixtures.generateOwnedAggregated();

        assertThat(code).contains("ReactiveOutputPortAggregateOwned<UUID>").doesNotContain(UNOWNED_PORT);
    }

    @Test
    void shouldNarrowAggregateToCallerScopeWhenEntityIsOwned() {

        final String code = R2dbcAdapterFixtures.generateOwnedAggregated();

        assertThat(code).contains("aggregate(final OwnershipScope scope,")
            .contains("return ReactorFlow.toFlow(aggregateExecutor.aggregateMatching(aggregate, ownership.narrow(");
    }

    @Test
    void shouldLeaveAggregateOutWhenAggregateDisabled() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).doesNotContain(EXECUTOR_FIELD).doesNotContain("ReactiveOutputPortAggregate");
    }
}
