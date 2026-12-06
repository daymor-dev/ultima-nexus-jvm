/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RunProgress} and {@link RunState}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RunProgressTest {

    /** A planned amount. */
    private static final int TOTAL = 5;

    /** The instant every test run started. */
    private static final Instant AT = Instant.parse("2026-11-18T10:00:00Z");

    @Test
    void shouldCallOnlyTheThreeEndingStatesTerminal() {

        assertThat(RunState.QUEUED.isTerminal()).isFalse();
        assertThat(RunState.RUNNING.isTerminal()).isFalse();
        assertThat(RunState.DONE.isTerminal()).isTrue();
        assertThat(RunState.FAILED.isTerminal()).isTrue();
        assertThat(RunState.NOT_NEEDED.isTerminal()).isTrue();
    }

    @Test
    void shouldDescribeRunThatFoundNothingToDo() {

        final RunProgress progress = RunProgress.notNeeded(AT);

        assertThat(progress.state()).isEqualTo(RunState.NOT_NEEDED);
        assertThat(progress.finishedAt()).isEqualTo(AT);
        assertThat(progress.batches().remaining()).isZero();
    }

    @Test
    void shouldRefuseMoreEndedThanPlanned() {

        assertThatThrownBy(() -> new RunCount(1, 2, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RunCount(2, 1, 2)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseNegativeCount() {

        assertThatThrownBy(() -> new RunCount(-1, 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCountWhatRemains() {

        assertThat(new RunCount(TOTAL, 2, 1).remaining()).isEqualTo(2);
    }

    @Test
    void shouldRefuseFinishTimeOnRunThatHasNotEndedAndNoneOnOneThatHas() {

        assertThatThrownBy(() -> new RunProgress(RunState.RUNNING, RunCount.NONE, RunCount.NONE, AT, AT))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RunProgress(RunState.DONE, RunCount.NONE, RunCount.NONE, AT, null))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
