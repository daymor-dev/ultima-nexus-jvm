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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventOrigin;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;

/**
 * Stamps events and hands them to the application's listener.
 *
 * {@snippet :
 *
 * AccountEventPublisher publisher = new AccountEventPublisher(events, clock);
 *
 * publisher.publish(AccountEventType.SIGN_IN_FAILED, accountId);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AccountEventPublisher {

    /** The application's listener. */
    private final AccountEvents events;

    /** Stamps each event. */
    private final Clock clock;

    /**
     * Creates the publisher.
     *
     * @param events the application's listener.
     * @param clock  stamps each event.
     */
    AccountEventPublisher(final AccountEvents events, final Clock clock) {

        this.events = Objects.requireNonNull(events, "events");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Publishes one event.
     *
     * @param type      what happened.
     * @param accountId the account concerned, if any.
     */
    void publish(final AccountEventType type, final @Nullable UUID accountId) {

        events.publish(new AccountEvent(type, accountId, clock.instant()));
    }

    /**
     * Publishes one event that says who caused it.
     *
     * @param type      what happened.
     * @param accountId the account concerned, if any.
     * @param origin    who caused it.
     */
    void publish(final AccountEventType type, final @Nullable UUID accountId, final AccountEventOrigin origin) {

        events.publish(new AccountEvent(type, accountId, clock.instant(), Objects.requireNonNull(origin, "origin")));
    }
}
