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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.broker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxRelay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link OutboxRelayScheduleAutoConfig}: the trigger exists only beside a relay, and polls inside the
 * {@link SystemWorkScope} the context publishes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutboxRelayScheduleAutoConfigTest {

    /** Runner pre-loaded with the auto-configuration under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(OutboxRelayScheduleAutoConfig.class));

    @Test
    void shouldNotScheduleWithoutRelay() {

        runner.run(context -> assertThat(context).doesNotHaveBean(ScheduledOutboxRelay.class));
    }

    @Test
    void shouldPollTheRelayInsideThePublishedSystemWorkScope() {

        final OutboxRelay relay = mock(OutboxRelay.class);
        final int[] depth = new int[1];
        final boolean[] inside = new boolean[1];
        final SystemWorkScope scope = () -> {

            depth[0]++;
            return () -> depth[0]--;
        };
        willAnswer(invocation -> {

            inside[0] = depth[0] > 0;
            return 0;
        }).given(relay).drain();

        runner.withBean(OutboxRelay.class, () -> relay)
            .withBean(SystemWorkScope.class, () -> scope)
            .run(context -> context.getBean(ScheduledOutboxRelay.class).poll());

        assertThat(inside[0]).isTrue();
    }
}
