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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.OperationMetricNames;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link PortMetricsPersistenceBehavior}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class PortMetricsPersistenceBehaviorTest {

    /** The wrapped output-port bean name. */
    private static final String PORT = "companyOutputPort";

    /** The metric tag key carrying the read/write kind. */
    private static final String KIND_KEY = "kind";

    /** The metric tag key carrying the call outcome. */
    private static final String OUTCOME_KEY = "outcome";

    /** The recorded metrics port. */
    @Mock
    private MetricsRecorder metricsRecorder;

    /** Captures the tag list passed to the recorder. */
    @Captor
    private ArgumentCaptor<List<MetricTag>> tagsCaptor;

    @Test
    void shouldRecordSuccessOutcomeWhenCallReturns() throws Exception {

        final PortMetricsPersistenceBehavior behavior = new PortMetricsPersistenceBehavior(metricsRecorder);

        final String result = behavior.around(PersistenceOperationKind.READ, PORT, () -> "ok");

        assertThat(result).isEqualTo("ok");
        then(metricsRecorder).should()
            .record(eq(OperationMetricNames.PORT_DURATION), any(Duration.class), tagsCaptor.capture());
        assertThat(tagsCaptor.getValue()).contains(MetricTag.of("port", PORT), MetricTag.of(KIND_KEY, "read"),
            MetricTag.of(OUTCOME_KEY, "success"));
    }

    @Test
    void shouldRecordFailureOutcomeAndPropagateWhenCallThrows() {

        final PortMetricsPersistenceBehavior behavior = new PortMetricsPersistenceBehavior(metricsRecorder);

        assertThatThrownBy(() -> behavior.around(PersistenceOperationKind.WRITE, PORT, () -> {

            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        then(metricsRecorder).should()
            .record(eq(OperationMetricNames.PORT_DURATION), any(Duration.class), tagsCaptor.capture());
        assertThat(tagsCaptor.getValue()).contains(MetricTag.of(KIND_KEY, "write"),
            MetricTag.of(OUTCOME_KEY, "failure"));
    }
}
