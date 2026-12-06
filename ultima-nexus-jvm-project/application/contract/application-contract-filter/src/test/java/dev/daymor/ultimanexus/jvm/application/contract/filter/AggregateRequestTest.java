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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AggregateRequest}: canonical-constructor null
 * rejection, defensive copying of both list components, the
 * unmodifiable-view contract on the exposed lists, and the singleton
 * identity of the {@link AggregateRequest#empty()} sentinel.
 *
 * <p>
 * Would regress if the canonical constructor ever stopped wrapping
 * its inputs with {@link List#copyOf(java.util.Collection)} or if
 * the empty-sentinel factory ever started returning a fresh instance
 * per call — both invariants the adapter layer assumes when it caches
 * an empty request across calls.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AggregateRequestTest {

    /** Wire form of a row-count projection. */
    private static final String COUNT_WIRE = "count()";

    /** Wire form of a numeric-sum projection. */
    private static final String SUM_WIRE = "revenue.sum()";

    /** Sample group-by field used in successful-construction tests. */
    private static final String STATUS = "status";

    /** Second sample group-by field. */
    private static final String COUNTRY = "country";

    @Test
    void shouldThrowNullPointerExceptionWhenProjectionsIsNull() {

        assertThatNullPointerException().isThrownBy(() -> new AggregateRequest(null, List.of()))
            .withMessage("projections");
    }

    @Test
    void shouldThrowNullPointerExceptionWhenGroupByIsNull() {

        assertThatNullPointerException().isThrownBy(() -> new AggregateRequest(List.of(), null)).withMessage("groupBy");
    }

    @Test
    void shouldDefensivelyCopyProjectionsAtConstruction() {

        final List<AggregateProjection> mutable = new ArrayList<>();
        mutable.add(AggregateProjection.parse(COUNT_WIRE));

        final AggregateRequest request = new AggregateRequest(mutable, List.of());
        mutable.add(AggregateProjection.parse(SUM_WIRE));

        assertThat(request.projections()).hasSize(1);
    }

    @Test
    void shouldDefensivelyCopyGroupByAtConstruction() {

        final List<String> mutable = new ArrayList<>();
        mutable.add(STATUS);

        final AggregateRequest request = new AggregateRequest(List.of(AggregateProjection.parse(COUNT_WIRE)), mutable);
        mutable.add(COUNTRY);

        assertThat(request.groupBy()).containsExactly(STATUS);
    }

    @Test
    void shouldRejectMutationOfReturnedProjections() {

        final AggregateRequest request = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_WIRE)), List.of());
        final AggregateProjection extra = AggregateProjection.parse(SUM_WIRE);

        assertThatThrownBy(() -> request.projections().add(extra)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectMutationOfReturnedGroupBy() {

        final AggregateRequest request
            = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_WIRE)), List.of(STATUS));

        assertThatThrownBy(() -> request.groupBy().add(COUNTRY)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldReturnTheSameInstanceForEmptyRequest() {

        assertThat(AggregateRequest.empty()).isSameAs(AggregateRequest.empty());
    }

    @Test
    void shouldReportEmptyForEmptyProjectionRequest() {

        assertThat(AggregateRequest.empty().isEmpty()).isTrue();
        assertThat(AggregateRequest.empty().projections()).isEmpty();
        assertThat(AggregateRequest.empty().groupBy()).isEmpty();
    }

    @Test
    void shouldReportNonEmptyWhenAtLeastOneProjectionPresent() {

        final AggregateRequest request = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_WIRE)), List.of());

        assertThat(request.isEmpty()).isFalse();
    }
}
