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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxRelay;

/**
 * Polls the transactional outbox: registers the {@link ScheduledOutboxRelay} once
 * {@link EventBackendAutoConfig} has registered an {@link OutboxRelay}, and enables scheduling for it.
 *
 * <p>
 * A separate auto-configuration ordered after the backend one, so the condition on the relay bean sees it. Each poll
 * runs inside the {@link SystemWorkScope} the tenancy runtime publishes, or none without it.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.events.backend=outbox
 * ultima-nexus.events.outbox.poll-interval=PT1S
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduledOutboxRelay
 * @since  0.9.0
 */
@AutoConfiguration(after = EventBackendAutoConfig.class)
@ConditionalOnClass(OutboxRelay.class)
@EnableScheduling
public class OutboxRelayScheduleAutoConfig {

    /**
     * Registers the scheduled trigger that drives the relay, only when the relay itself is present.
     *
     * @param  relay           the relay drained on each poll.
     * @param  systemWorkScope the scope each poll runs in, absent without the tenancy runtime.
     * @return                 the scheduled trigger.
     */
    @Bean
    @ConditionalOnBean(OutboxRelay.class)
    @ConditionalOnMissingBean
    public ScheduledOutboxRelay ultimaNexusScheduledOutboxRelay(
        final OutboxRelay relay, final ObjectProvider<SystemWorkScope> systemWorkScope) {

        return new ScheduledOutboxRelay(relay, systemWorkScope.getIfAvailable(SystemWorkScope::none));
    }
}
