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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves the {@code ultima-nexus.schedule.tasks.<name>.retention|batch-size|max-batches} keys retune a declared
 * expiry policy, only for the named purge, and that a value outside its bound is refused at start-up.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExpiryPropertiesAutoConfigTest {

    /** The purge the tests retune. */
    private static final String NAME = "login-attempt-expiry";

    /** The policy declared in code. */
    private static final ExpiryPolicy DECLARED = new ExpiryPolicy(Duration.ofDays(30), 1_000, 100);

    /** The cadence the same task is configured with. */
    private static final Duration CADENCE = Duration.ofSeconds(15);

    /** The tuned retention. */
    private static final Duration RETENTION = Duration.ofDays(7);

    /** The tuned spent retention in minutes. */
    private static final int TUNED_MINUTES = 5;

    /** The tuned spent retention. */
    private static final Duration TUNED_SPENT = Duration.ofMinutes(TUNED_MINUTES);

    /** The tuned batch size. */
    private static final int TUNED_SIZE = 50;

    /** The tuned batch count. */
    private static final int TUNED_COUNT = 3;

    /** The prefix of the purge's keys. */
    private static final String PREFIX = "ultima-nexus.schedule.tasks.login-attempt-expiry.";

    /** The batch-size key and its assignment. */
    private static final String BATCH_SIZE = PREFIX + "batch-size=";

    /** The runner exercising the scheduling auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ScheduleAutoConfig.class));

    @Test
    void shouldKeepTheDeclaredPolicyWhenNothingIsConfigured() {

        runner.run(
            context -> assertThat(context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED)).isEqualTo(DECLARED));
    }

    @Test
    void shouldReplaceEachConfiguredMemberAndKeepTheOthers() {

        runner.withPropertyValues(PREFIX + "retention=7d", BATCH_SIZE + TUNED_SIZE)
            .run(context -> assertThat(context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED))
                .isEqualTo(new ExpiryPolicy(RETENTION, TUNED_SIZE, DECLARED.maxBatches())));
    }

    @Test
    void shouldReplaceTheBatchCountWhenConfigured() {

        runner.withPropertyValues(PREFIX + "max-batches=" + TUNED_COUNT)
            .run(context -> assertThat(context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED).maxBatches())
                .isEqualTo(TUNED_COUNT));
    }

    @Test
    void shouldReplaceTheSpentRetentionWhenConfiguredAndLeaveTheExpiryRetention() {

        runner.withPropertyValues(PREFIX + "spent-retention=5m").run(context -> {

            final ExpiryPolicy tuned = context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED);

            assertThat(tuned.spentRetention()).isEqualTo(TUNED_SPENT);
            assertThat(tuned.retention()).isEqualTo(DECLARED.retention());
        });
    }

    @Test
    void shouldRefuseNegativeSpentRetention() {

        runner.withPropertyValues(PREFIX + "spent-retention=-1h")
            .run(context -> assertThatThrownBy(() -> context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("spent retention"));
    }

    @Test
    void shouldNotRetuneAnotherPurge() {

        runner.withPropertyValues(PREFIX + "retention=1m")
            .run(context -> assertThat(context.getBean(ExpiryPolicies.class).resolve("other-expiry", DECLARED))
                .isEqualTo(DECLARED));
    }

    @Test
    void shouldAcceptZeroRetention() {

        runner.withPropertyValues(PREFIX + "retention=0s")
            .run(context -> assertThat(context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED).retention())
                .isEqualTo(Duration.ZERO));
    }

    @Test
    void shouldRefuseBatchSizeAboveTheCapNamingThePurge() {

        runner.withPropertyValues(BATCH_SIZE + (ExpiryPolicy.MAX_BATCH_SIZE + 1))
            .run(context -> assertThatThrownBy(() -> context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(NAME)
                .hasMessageContaining("batch size"));
    }

    @Test
    void shouldRefuseNonPositiveBatchCount() {

        runner.withPropertyValues(PREFIX + "max-batches=0")
            .run(context -> assertThatThrownBy(() -> context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("batch count"));
    }

    @Test
    void shouldRefuseNegativeRetention() {

        runner.withPropertyValues(PREFIX + "retention=-1h")
            .run(context -> assertThatThrownBy(() -> context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("retention"));
    }

    @Test
    void shouldBackOffWhenTheApplicationSuppliesItsOwnPolicies() {

        runner.withUserConfiguration(OwnPoliciesConfig.class)
            .run(context -> assertThat(context.getBean(ExpiryPolicies.class).resolve(NAME, DECLARED).batchSize())
                .isEqualTo(1));
    }

    @Test
    void shouldStillBindTheCadenceKeysOfTheSameTask() {

        runner.withPropertyValues(BATCH_SIZE + "5", PREFIX + "fixed-delay=15s")
            .run(context -> assertThat(context.getBean(ScheduleProperties.class).tasks().get(NAME).fixedDelay())
                .isEqualTo(CADENCE));
    }

    /** Supplies an application-owned resolver. */
    @Configuration(proxyBeanMethods = false)
    static class OwnPoliciesConfig {

        @Bean
        ExpiryPolicies ownPolicies() {

            return (name, declared) -> new ExpiryPolicy(declared.retention(), 1, 1);
        }
    }
}
