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

package dev.daymor.ultimanexus.jvm.application.contract.filter;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CountableFiltered} verifying that the
 * inherited {@code count()} verb routes through the filter-aware
 * primary method using {@link FilterRequest#empty()}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CountableFilteredTest {

    /** Constant returned by the spy implementation. */
    private static final long EXPECTED_COUNT = 42L;

    @Test
    void shouldRouteUnfilteredCountThroughFilteredOverloadWithEmptyRequest() {

        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final CountableFiltered<UUID> service = filter -> {

            capturedFilter.set(filter);
            return EXPECTED_COUNT;
        };

        final long total = service.count();

        assertThat(total).isEqualTo(EXPECTED_COUNT);
        assertThat(capturedFilter.get()).isNotNull().satisfies(filter -> assertThat(filter.isEmpty()).isTrue());
    }

    @Test
    void shouldDelegateFilteredCountDirectlyWithoutWrapping() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of("name", Operator.EQ, "Acme"));
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final CountableFiltered<UUID> service = filter -> {

            capturedFilter.set(filter);
            return EXPECTED_COUNT;
        };

        final long total = service.count(request);

        assertThat(total).isEqualTo(EXPECTED_COUNT);
        assertThat(capturedFilter.get()).isSameAs(request);
    }
}
