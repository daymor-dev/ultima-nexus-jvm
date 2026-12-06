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

package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RoundRobinInstanceSelector}, covering even
 * distribution across candidates, the empty and single-candidate edges, and
 * that selection stays in range once the internal cursor overflows.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RoundRobinInstanceSelectorTest {

    /** The logical service name under test. */
    private static final String BILLING = "billing";

    /** The number of candidate instances used by the distribution tests. */
    private static final int INSTANCE_COUNT = 3;

    /** The number of selections made when asserting even distribution. */
    private static final int SELECTION_ROUNDS = 9;

    /** The expected number of times each instance is chosen over the rounds. */
    private static final int EXPECTED_PER_INSTANCE = SELECTION_ROUNDS / INSTANCE_COUNT;

    @Test
    void shouldReturnNothingWhenThereIsNoCandidate() {

        final InstanceSelector selector = new RoundRobinInstanceSelector();

        assertThat(selector.select(List.of())).isNull();
    }

    @Test
    void shouldReturnTheOnlyCandidateWhenThereIsOne() {

        final InstanceSelector selector = new RoundRobinInstanceSelector();
        final ServiceInstance only = ServiceInstance.of(BILLING, "https://billing.internal");

        assertThat(selector.select(List.of(only))).isEqualTo(only);
    }

    @Test
    void shouldSpreadSelectionsEvenlyWhenThereAreSeveralCandidates() {

        final InstanceSelector selector = new RoundRobinInstanceSelector();
        final List<ServiceInstance> candidates = instances();
        final List<ServiceInstance> chosen = new ArrayList<>(SELECTION_ROUNDS);

        for (int round = 0; round < SELECTION_ROUNDS; round++) {

            chosen.add(selector.select(candidates));
        }

        assertThat(chosen).filteredOn(candidates.getFirst()::equals).hasSize(EXPECTED_PER_INSTANCE);
        assertThat(chosen).filteredOn(candidates.getLast()::equals).hasSize(EXPECTED_PER_INSTANCE);
    }

    @Test
    void shouldKeepSelectingInRangeWhenTheCursorOverflows() {

        final InstanceSelector selector = new RoundRobinInstanceSelector();
        final List<ServiceInstance> candidates = instances();

        for (int round = 0; round < SELECTION_ROUNDS; round++) {

            assertThat(selector.select(candidates)).isIn(candidates);
        }
    }

    private static List<ServiceInstance> instances() {

        final List<ServiceInstance> candidates = new ArrayList<>(INSTANCE_COUNT);

        for (int index = 0; index < INSTANCE_COUNT; index++) {

            candidates.add(ServiceInstance.of(BILLING, "https://billing-" + index + ".internal"));
        }
        return candidates;
    }
}
