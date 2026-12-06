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

import java.util.Objects;

import org.springframework.scheduling.annotation.Scheduled;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxRelay;

/**
 * Scheduled trigger that drives the {@link OutboxRelay} on the interval
 * configured by {@code ultima-nexus.events.outbox.poll-interval}.
 *
 * <p>
 * Kept separate from the relay itself so the relay stays a plain,
 * framework-agnostic component and the schedule lives entirely in the
 * configuration layer. The poll runs with a fixed delay — the next poll
 * starts only after the previous one finishes — so a slow broker never
 * stacks overlapping drains.
 * </p>
 *
 * <p>
 * The outbox belongs to no tenant, so each poll runs inside the
 * {@link SystemWorkScope}: under a JPA tenancy runtime the transaction the
 * relay begins opens its Hibernate session with no tenant bound, and the
 * relay reaches only the outbox table.
 * </p>
 *
 * {@snippet :
 *
 * ScheduledOutboxRelay trigger = new ScheduledOutboxRelay(outboxRelay, systemWorkScope);
 * // the @Scheduled poll() method is invoked by Spring's scheduler
 * }
 *
 * @author Malcolm Rozé
 * @see    OutboxRelay
 * @since  0.9.0
 */
public final class ScheduledOutboxRelay {

    /** The relay drained on each scheduled poll. */
    private final OutboxRelay relay;

    /** The scope each poll runs in, as work that belongs to no tenant. */
    private final SystemWorkScope systemWorkScope;

    /**
     * Creates a scheduled trigger for the given relay.
     *
     * @param relay           the relay drained on each poll, never
     *                        {@code null}.
     * @param systemWorkScope the scope each poll runs in.
     */
    public ScheduledOutboxRelay(final OutboxRelay relay, final SystemWorkScope systemWorkScope) {

        this.relay = Objects.requireNonNull(relay, "relay");
        this.systemWorkScope = Objects.requireNonNull(systemWorkScope, "systemWorkScope");
    }

    /**
     * Drains one batch of outbox rows; invoked by Spring's scheduler.
     */
    @Scheduled(fixedDelayString = "${ultima-nexus.events.outbox.poll-interval:PT1S}")
    public void poll() {

        try (SystemWorkScope.Scope _ = systemWorkScope.enter()) {

            relay.drain();
        }
    }
}
