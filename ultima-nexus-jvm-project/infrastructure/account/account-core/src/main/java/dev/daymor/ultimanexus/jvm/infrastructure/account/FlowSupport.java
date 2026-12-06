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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Clock;
import java.util.Objects;

import lombok.AccessLevel;
import lombok.Getter;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;

/**
 * What every credential flow shares: the one-time codes, the mails, where the state-dependent work runs, the clock
 * and the audit hook.
 *
 * {@snippet :
 *
 * FlowSupport support = new FlowSupport(codes, mailer, BackgroundWork.detached(), Clock.systemUTC(), events);
 * }
 *
 * @author Malcolm Rozé
 * @see    PasswordChanges
 * @since  0.9.0
 */
public final class FlowSupport {

    /** The one-time codes. */
    @Getter(AccessLevel.PACKAGE)
    private final OneTimeTokenService codes;

    /** Sends the mails. */
    @Getter(AccessLevel.PACKAGE)
    private final AccountMailer mailer;

    /** Runs the state-dependent work after the answer. */
    @Getter(AccessLevel.PACKAGE)
    private final BackgroundWork background;

    /** The clock. */
    @Getter(AccessLevel.PACKAGE)
    private final Clock clock;

    /** The audit hook. */
    @Getter(AccessLevel.PACKAGE)
    private final AccountEvents events;

    /**
     * Groups the shared services.
     *
     * @param codes      the one-time codes.
     * @param mailer     sends the mails.
     * @param background runs the part of a public flow that depends on stored state, after the answer.
     * @param clock      the clock.
     * @param events     the audit hook.
     */
    public FlowSupport(
        final OneTimeTokenService codes, final AccountMailer mailer, final BackgroundWork background, final Clock clock,
        final AccountEvents events) {

        this.codes = Objects.requireNonNull(codes, "codes");
        this.mailer = Objects.requireNonNull(mailer, "mailer");
        this.background = Objects.requireNonNull(background, "background");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = Objects.requireNonNull(events, "events");
    }
}
