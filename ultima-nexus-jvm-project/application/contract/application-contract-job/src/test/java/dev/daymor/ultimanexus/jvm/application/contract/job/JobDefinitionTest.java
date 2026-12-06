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

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JobDefinition} and {@link JobDefinitions}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobDefinitionTest {

    /** The kind every definition declares. */
    private static final String KIND = "report.render";

    /** The adjusted deadline. */
    private static final Duration TWO_MINUTES = Duration.ofMinutes(2);

    /** The adjusted concurrency. */
    private static final int FOUR = 4;

    @Test
    void shouldRunJobsSeriallyWhenOnlyTheKindIsGiven() {

        final JobDefinition definition = JobDefinition.of(KIND);

        assertThat(definition).extracting(JobDefinition::concurrency, JobDefinition::keyPolicy)
            .containsExactly(1, JobKeyPolicy.QUEUE);
    }

    @Test
    void shouldKeepTheDedupeKeyForeverWhenNoScopeIsGiven() {

        assertThat(JobDefinition.of(KIND).dedupeScope()).isEqualTo(JobDedupeScope.ALWAYS);
        assertThat(JobDefinition.of(KIND).withDedupeScope(JobDedupeScope.WHILE_ACTIVE).dedupeScope())
            .isEqualTo(JobDedupeScope.WHILE_ACTIVE);
    }

    @Test
    void shouldKeepEveryOtherValueWhenOneIsAdjusted() {

        final JobDefinition definition = JobDefinition.of(KIND)
            .withDeadline(TWO_MINUTES)
            .withConcurrency(FOUR)
            .withKeyPolicy(JobKeyPolicy.REPLACE);

        assertThat(definition).isEqualTo(new JobDefinition(KIND, JobRetryPolicy.defaultPolicy(), TWO_MINUTES, FOUR,
            JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS));
    }

    @Test
    void shouldRefuseTheDefinitionWhenTheDeadlineIsZero() {

        assertThatThrownBy(() -> new JobDefinition(KIND, JobRetryPolicy.defaultPolicy(), Duration.ZERO, 1,
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseTheDefinitionWhenTheKindIsBlank() {

        assertThatThrownBy(() -> new JobDefinition(" ", JobRetryPolicy.defaultPolicy(), TWO_MINUTES, 1,
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldIndexTheDefinitionsByKindWhenEachKindIsDeclaredOnce() {

        final JobDefinition other = JobDefinition.of("mail.send");

        assertThat(JobDefinitions.byKind(List.of(JobDefinition.of(KIND), other))).containsKeys(KIND, other.kind());
    }

    @Test
    void shouldRefuseTheIndexWhenTwoHandlersDeclareTheSameKind() {

        final List<JobDefinition> duplicated = List.of(JobDefinition.of(KIND), JobDefinition.of(KIND));

        assertThatThrownBy(() -> JobDefinitions.byKind(duplicated)).isInstanceOf(IllegalStateException.class);
    }
}
