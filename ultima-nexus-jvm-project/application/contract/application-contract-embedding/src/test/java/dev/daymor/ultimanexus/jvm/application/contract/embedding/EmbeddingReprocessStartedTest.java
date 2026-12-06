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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link EmbeddingReprocessStarted}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmbeddingReprocessStartedTest {

    /** The run the answers name. */
    private static final RunRef RUN = RunRef.of(new RunHandle(RunHandle.EMBEDDING, "docs", Instant.EPOCH, 2));

    /** A result with every field set. */
    private static final EmbeddingReprocessResult RESULT = new EmbeddingReprocessResult(
        EmbeddingReprocessResult.Reason.QUOTA_EXHAUSTED, 2, 3, 1, 4, "after", Instant.parse("2026-11-19T00:00:00Z"));

    @Test
    void shouldKeepEveryFieldOfTheResultAndAddTheRun() {

        final EmbeddingReprocessStarted started = EmbeddingReprocessStarted.of(RESULT, RUN);

        assertThat(started.run()).isEqualTo(RUN);
        assertThat(started.result()).isEqualTo(RESULT);
    }

    @Test
    void shouldRefuseAnswerWithoutRun() {

        assertThatThrownBy(() -> EmbeddingReprocessStarted.of(RESULT, null)).isInstanceOf(NullPointerException.class);
    }
}
