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

package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import java.util.List;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OperationObservationPredicate}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OperationObservationPredicateTest {

    /** The fixed framework metric name passed to the predicate. */
    private static final String METRIC = "ultima-nexus.crud";

    /** Sample observed operation name. */
    private static final String SAVE = "save";

    /** Sample non-selected operation name. */
    private static final String FIND_BY_ID = "findById";

    /** Sample second observed operation name. */
    private static final String DELETE_BY_ID = "deleteById";

    private static Observation.Context contextWithOperation(final String operation) {

        final Observation.Context context = new Observation.Context();
        context.addLowCardinalityKeyValue(KeyValue.of("operation", operation));
        return context;
    }

    @Test
    void shouldObserveEverythingWhenAllowListEmpty() {

        final OperationObservationPredicate predicate = new OperationObservationPredicate(List.of());

        assertThat(predicate.test(METRIC, contextWithOperation(FIND_BY_ID))).isTrue();
    }

    @Test
    void shouldObserveSelectedOperation() {

        final OperationObservationPredicate predicate = new OperationObservationPredicate(List.of(SAVE, DELETE_BY_ID));

        assertThat(predicate.test(METRIC, contextWithOperation(SAVE))).isTrue();
    }

    @Test
    void shouldRejectUnselectedOperation() {

        final OperationObservationPredicate predicate = new OperationObservationPredicate(List.of(SAVE, DELETE_BY_ID));

        assertThat(predicate.test(METRIC, contextWithOperation(FIND_BY_ID))).isFalse();
    }

    @Test
    void shouldLeaveNonFrameworkObservationsUntouched() {

        final OperationObservationPredicate predicate = new OperationObservationPredicate(List.of(SAVE));

        assertThat(predicate.test("http.server.requests", new Observation.Context())).isTrue();
    }
}
