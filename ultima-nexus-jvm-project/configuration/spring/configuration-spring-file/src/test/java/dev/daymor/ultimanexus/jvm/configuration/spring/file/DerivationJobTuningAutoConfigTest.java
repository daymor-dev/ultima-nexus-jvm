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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitionTuning;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryPolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the job definition of a generated background derivation is tuned per kind from
 * {@code ultima-nexus.file.derivation.jobs}, and left exactly as it is when nothing is configured.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DerivationJobTuningAutoConfigTest {

    /** The kind the tests tune. */
    private static final String KIND = "track.stream.derive";

    /** Another kind, which must stay as it is. */
    private static final String OTHER_KIND = "track.cover.derive";

    /** The prefix of the properties tuning {@link #KIND}. */
    private static final String PREFIX = "ultima-nexus.file.derivation.jobs[" + KIND + "].";

    /** The property setting the concurrency, after the prefix. */
    private static final String CONCURRENCY_KEY = "concurrency=";

    /** The configured wait before the first retry. */
    private static final Duration INITIAL_DELAY = Duration.ofSeconds(5);

    /** The configured longest wait between attempts. */
    private static final Duration MAX_DELAY = Duration.ofMinutes(10);

    /** The configured deadline. */
    private static final Duration DEADLINE = Duration.ofMinutes(20);

    /** The configured number of attempts. */
    private static final int ATTEMPTS = 3;

    /** The configured concurrency. */
    private static final int CONCURRENCY = 2;

    /** The runner with the tuning auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(DerivationJobTuningAutoConfig.class));

    private static JobDefinition defaults(final String kind) {

        return JobDefinition.of(kind).withKeyPolicy(JobKeyPolicy.REPLACE);
    }

    @Test
    void shouldLeaveEveryDefinitionUnchangedWhenNothingIsConfigured() {

        runner.run(context -> assertThat(context.getBean(JobDefinitionTuning.class).tune(defaults(KIND)))
            .isEqualTo(defaults(KIND)));
    }

    @Test
    void shouldOverrideOnlyTheValuesConfiguredForTheKind() {

        runner
            .withPropertyValues(PREFIX + CONCURRENCY_KEY + CONCURRENCY, PREFIX + "deadline=20m",
                PREFIX + "max-attempts=" + ATTEMPTS, PREFIX + "initial-delay=5s", PREFIX + "multiplier=3",
                PREFIX + "max-delay=10m")
            .run(context -> {

                final JobDefinitionTuning tuning = context.getBean(JobDefinitionTuning.class);
                final JobDefinition tuned = tuning.tune(defaults(KIND));

                assertThat(tuned).returns(CONCURRENCY, JobDefinition::concurrency)
                    .returns(DEADLINE, JobDefinition::deadline)
                    .returns(JobKeyPolicy.REPLACE, JobDefinition::keyPolicy);
                assertThat(tuned.retryPolicy()).returns(ATTEMPTS, JobRetryPolicy::maxAttempts)
                    .returns(INITIAL_DELAY, JobRetryPolicy::initialDelay)
                    .returns(MAX_DELAY, JobRetryPolicy::maxDelay);
                assertThat(tuning.tune(defaults(OTHER_KIND))).isEqualTo(defaults(OTHER_KIND));
            });
    }

    @Test
    void shouldKeepTheDefaultRetryPolicyWhenOnlyTheConcurrencyIsConfigured() {

        runner.withPropertyValues(PREFIX + CONCURRENCY_KEY + CONCURRENCY)
            .run(context -> assertThat(context.getBean(JobDefinitionTuning.class).tune(defaults(KIND)))
                .isEqualTo(defaults(KIND).withConcurrency(CONCURRENCY)));
    }

    @Test
    void shouldRefuseValuesNoJobCouldRunWithAtStartup() {

        runner.withPropertyValues(PREFIX + "concurrency=0").run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues(PREFIX + "max-attempts=0").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldBackOffWhenTheApplicationDeclaresItsOwnTuning() {

        final JobDefinitionTuning own = definition -> definition;

        runner.withBean(JobDefinitionTuning.class, () -> own)
            .run(context -> assertThat(context).hasSingleBean(JobDefinitionTuning.class));
    }
}
