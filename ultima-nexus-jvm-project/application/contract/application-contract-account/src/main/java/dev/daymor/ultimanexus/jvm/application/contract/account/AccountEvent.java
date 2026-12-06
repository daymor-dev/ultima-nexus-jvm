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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * One thing that happened to an account.
 *
 * <p>
 * Carries identifiers only: no username, no address, no secret, so a listener that writes it to a log or a metric
 * store keeps no personal data.
 * </p>
 *
 * {@snippet :
 *
 * AccountEvent event = new AccountEvent(AccountEventType.SIGN_IN_FAILED, accountId, Instant.now());
 * }
 *
 * @param  type      what happened.
 * @param  accountId the account concerned, or {@code null} when the sign-in named none.
 * @param  at        when.
 * @param  origin    who caused it, set on {@code FEDERATED_LINKED} and {@code FEDERATED_UNLINKED}, {@code null} on
 *                   every other event.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record AccountEvent(
    AccountEventType type, @Nullable UUID accountId, Instant at, @Nullable AccountEventOrigin origin) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param type      what happened.
     * @param accountId the account concerned, if any.
     * @param at        when.
     * @param origin    who caused it, if the event type tells the two apart.
     */
    public AccountEvent {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(at, "at");
    }

    /**
     * Creates an event whose type does not tell who caused it.
     *
     * @param type      what happened.
     * @param accountId the account concerned, if any.
     * @param at        when.
     */
    public AccountEvent(final AccountEventType type, final @Nullable UUID accountId, final Instant at) {

        this(type, accountId, at, null);
    }
}
