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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JobDefinitionTuning}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobDefinitionTuningTest {

    /** The deadline the tuning sets. */
    private static final Duration LONGER = Duration.ofMinutes(30);

    /** The kind the tests tune. */
    private static final String KIND = "track.stream.derive";

    @Test
    void shouldLeaveTheDefinitionExactlyAsItIsWhenThereIsNoTuning() {

        // Arrange
        final JobDefinition defaults = JobDefinition.of(KIND).withKeyPolicy(JobKeyPolicy.REPLACE);

        // Act / Assert
        assertThat(JobDefinitionTuning.NONE.tune(defaults)).isSameAs(defaults);
    }

    @Test
    void shouldLetTuningReplaceWhatItWishesAndNothingElse() {

        // Arrange
        final JobDefinitionTuning tuning = defaults -> defaults.withDeadline(LONGER);
        final JobDefinition defaults = JobDefinition.of(KIND).withKeyPolicy(JobKeyPolicy.REPLACE);

        // Act
        final JobDefinition tuned = tuning.tune(defaults);

        // Assert
        assertThat(tuned).isEqualTo(defaults.withDeadline(LONGER));
        assertThat(tuned.keyPolicy()).isEqualTo(JobKeyPolicy.REPLACE);
    }
}
