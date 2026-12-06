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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FetchPlan} factory methods, deduplication,
 * null/blank rejection, and merge composition.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FetchPlanTest {

    /** First sample relationship path. */
    private static final String COMPANY = "company";

    /** Second sample relationship path. */
    private static final String TAGS = "tags";

    /** Nested sample relationship path. */
    private static final String COMPANY_ADDRESS = "company.address";

    /** Diagnostic substring asserted on path-validation failures. */
    private static final String NULL_OR_BLANK_MESSAGE = "must not be null or blank";

    @Test
    void shouldReturnEmptySingletonWhenEmptyFactoryCalled() {

        final FetchPlan empty = FetchPlan.empty();

        assertThat(empty.isEmpty()).isTrue();
        assertThat(empty.paths()).isEmpty();
        assertThat(FetchPlan.empty()).isSameAs(empty);
    }

    @Test
    void shouldBuildPlanFromVarargsWhenOfFactoryCalled() {

        final FetchPlan plan = FetchPlan.of(COMPANY, TAGS);

        assertThat(plan.paths()).containsExactly(COMPANY, TAGS);
        assertThat(plan.isEmpty()).isFalse();
    }

    @Test
    void shouldBuildPlanFromListWhenOfListFactoryCalled() {

        final FetchPlan plan = FetchPlan.of(List.of(COMPANY, COMPANY_ADDRESS));

        assertThat(plan.paths()).containsExactly(COMPANY, COMPANY_ADDRESS);
    }

    @Test
    void shouldDeduplicateRepeatedPathsWhilePreservingFirstOccurrenceOrder() {

        final FetchPlan plan = FetchPlan.of(COMPANY, TAGS, COMPANY);

        assertThat(plan.paths()).containsExactly(COMPANY, TAGS);
    }

    @Test
    void shouldRejectNullPathWithIllegalArgumentException() {

        assertThatThrownBy(() -> FetchPlan.of(COMPANY, null)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(NULL_OR_BLANK_MESSAGE);
    }

    @Test
    void shouldRejectBlankPathWithIllegalArgumentException() {

        assertThatThrownBy(() -> FetchPlan.of(COMPANY, "   ")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(NULL_OR_BLANK_MESSAGE);
    }

    @Test
    void shouldUnionDeduplicatedPathsWhenMergedWithOtherPlan() {

        final FetchPlan baseline = FetchPlan.of(COMPANY, TAGS);
        final FetchPlan request = FetchPlan.of(TAGS, COMPANY_ADDRESS);

        final FetchPlan merged = baseline.merge(request);

        assertThat(merged.paths()).containsExactly(COMPANY, TAGS, COMPANY_ADDRESS);
    }

    @Test
    void shouldReturnReceiverWhenMergingWithEmptyPlan() {

        final FetchPlan baseline = FetchPlan.of(COMPANY);

        final FetchPlan merged = baseline.merge(FetchPlan.empty());

        assertThat(merged).isSameAs(baseline);
    }

    @Test
    void shouldReturnOtherWhenReceiverIsEmpty() {

        final FetchPlan request = FetchPlan.of(COMPANY);

        final FetchPlan merged = FetchPlan.empty().merge(request);

        assertThat(merged).isSameAs(request);
    }
}
