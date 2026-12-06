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

import java.time.Duration;
import java.util.Objects;

import lombok.Builder;

import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;

/**
 * How long each one-time code works and how often one may be asked for.
 *
 * <p>
 * The defaults are short: a reset code 30 minutes, a password-change code 15 minutes, an address-change code one
 * hour, a verification code and the code that reverts an address change 24 hours. No lifetime may exceed 24 hours,
 * whatever is configured: a mailbox is read late, but a code that lives for days is a credential nobody is
 * watching.
 * </p>
 *
 * <p>
 * The codes of an application's own purposes (issued with {@link OneTimeTokenService#issue}) follow another limit,
 * {@code applicationMaximum}: 24 hours unless the operator raises it, and never above
 * {@link #APPLICATION_HARD_CAP}, one year. A link in a bulk mail, such as an unsubscribe link, must keep working
 * for the weeks it takes to be read and acted on; it grants one narrow action, is stored only as a hash and works
 * once. The purposes of the module itself (reset, verification, change) stay under the 24 hours whoever asks.
 * </p>
 *
 * {@snippet :
 *
 * OneTimeSettings strict = OneTimeSettings.defaults().toBuilder().passwordReset(Duration.ofMinutes(10)).build();
 * }
 *
 * @param  verification       how long an address verification code works.
 * @param  passwordReset      how long a reset code works.
 * @param  passwordChange     how long a password-change code works.
 * @param  emailChange        how long an address-change code works.
 * @param  emailChangeReport  how long the code that reverts an address change works.
 * @param  resendInterval     the shortest time between two codes of one purpose for one account; a request inside
 *                            it sends nothing and says nothing.
 * @param  applicationMaximum the longest an application's own purpose may work: from 24 hours to
 *                            {@link #APPLICATION_HARD_CAP}.
 * @author                    Malcolm Rozé
 * @since                     0.9.0
 */
@Builder(toBuilder = true)
public record OneTimeSettings(
    Duration verification, Duration passwordReset, Duration passwordChange, Duration emailChange,
    Duration emailChangeReport, Duration resendInterval, Duration applicationMaximum) {

    /** The longest a code of the module's own purposes may work. */
    public static final Duration MAXIMUM = Duration.ofHours(24);

    /**
     * The longest any code of an application's own purpose may work, whatever is configured: one year. Beyond it a
     * mailed link is a standing credential; an application that needs to act for longer asks the person again.
     */
    public static final Duration APPLICATION_HARD_CAP = Duration.ofDays(365);

    /** The start of the refusal of a lifetime. */
    private static final String LIFETIME_PREFIX = "The ";

    /** The default lifetime of a verification code, in hours. */
    private static final long VERIFICATION_HOURS = 24;

    /** The default lifetime of a reset code, in minutes. */
    private static final long RESET_MINUTES = 30;

    /** The default lifetime of a password-change code, in minutes. */
    private static final long CHANGE_MINUTES = 15;

    /** The default lifetime of an address-change code, in hours. */
    private static final long EMAIL_CHANGE_HOURS = 1;

    /** The default lifetime of an address-change report code, in hours. */
    private static final long REPORT_HOURS = 24;

    /** The default resend interval, in minutes. */
    private static final long RESEND_MINUTES = 1;

    /**
     * Canonical constructor refusing a lifetime that is not positive or exceeds the cap.
     *
     * @param verification       how long a verification code works.
     * @param passwordReset      how long a reset code works.
     * @param passwordChange     how long a password-change code works.
     * @param emailChange        how long an address-change code works.
     * @param emailChangeReport  how long a report code works.
     * @param resendInterval     the shortest time between two codes.
     * @param applicationMaximum the longest an application's own purpose may work.
     */
    public OneTimeSettings {

        requireWithinCap(verification, "verification");
        requireWithinCap(passwordReset, "passwordReset");
        requireWithinCap(passwordChange, "passwordChange");
        requireWithinCap(emailChange, "emailChange");
        requireWithinCap(emailChangeReport, "emailChangeReport");
        Objects.requireNonNull(resendInterval, "resendInterval");

        if (resendInterval.isNegative()) {

            throw new IllegalArgumentException("The resend interval cannot be negative.");
        }
        Objects.requireNonNull(applicationMaximum, "applicationMaximum");

        if (applicationMaximum.compareTo(MAXIMUM) < 0 || applicationMaximum.compareTo(APPLICATION_HARD_CAP) > 0) {

            throw new IllegalArgumentException("The application code maximum must be from "
                + MAXIMUM.toHours()
                + " hours to "
                + APPLICATION_HARD_CAP.toDays()
                + " days.");
        }
    }

    /**
     * Creates the settings with the module's own limit of 24 hours for the codes of an application's purposes.
     *
     * @param verification      how long a verification code works.
     * @param passwordReset     how long a reset code works.
     * @param passwordChange    how long a password-change code works.
     * @param emailChange       how long an address-change code works.
     * @param emailChangeReport how long a report code works.
     * @param resendInterval    the shortest time between two codes.
     */
    public OneTimeSettings(
        final Duration verification, final Duration passwordReset, final Duration passwordChange,
        final Duration emailChange, final Duration emailChangeReport, final Duration resendInterval) {

        this(verification, passwordReset, passwordChange, emailChange, emailChangeReport, resendInterval, MAXIMUM);
    }

    /**
     * The module's recommended lifetimes.
     *
     * {@snippet :
     *
     * OneTimeSettings settings = OneTimeSettings.defaults();
     * }
     *
     * @return reset 30 minutes, password change 15 minutes, address change one hour, verification and report 24
     *         hours, one code a minute, an application's own purposes 24 hours.
     */
    public static OneTimeSettings defaults() {

        return new OneTimeSettings(Duration.ofHours(VERIFICATION_HOURS), Duration.ofMinutes(RESET_MINUTES),
            Duration.ofMinutes(CHANGE_MINUTES), Duration.ofHours(EMAIL_CHANGE_HOURS), Duration.ofHours(REPORT_HOURS),
            Duration.ofMinutes(RESEND_MINUTES), MAXIMUM);
    }

    /**
     * How long a code of a purpose works.
     *
     * {@snippet :
     *
     * Duration lifetime = settings.lifetimeOf(OneTimePurpose.PASSWORD_RESET);
     * }
     *
     * @param  purpose the purpose.
     * @return         the lifetime.
     */
    public Duration lifetimeOf(final OneTimePurpose purpose) {

        return switch (purpose) {

            case EMAIL_VERIFICATION -> verification;
            case PASSWORD_RESET -> passwordReset;
            case PASSWORD_CHANGE -> passwordChange;
            case EMAIL_CHANGE -> emailChange;
            case EMAIL_CHANGE_REPORT -> emailChangeReport;
        };
    }

    /**
     * The longest a code of a purpose name may work: 24 hours for the module's own purposes, the configured
     * application maximum for any other.
     *
     * {@snippet :
     *
     * Duration longest = settings.maximumFor("UNSUBSCRIBE");
     * }
     *
     * @param  purpose the purpose name.
     * @return         the longest lifetime.
     */
    public Duration maximumFor(final String purpose) {

        for (final OneTimePurpose own: OneTimePurpose.values()) {

            if (own.name().equals(purpose)) {

                return MAXIMUM;
            }
        }
        return applicationMaximum;
    }

    private static void requireWithinCap(final Duration value, final String name) {

        Objects.requireNonNull(value, name);

        if (value.isZero() || value.isNegative()) {

            throw new IllegalArgumentException(LIFETIME_PREFIX + name + " lifetime must be longer than zero.");
        }

        if (value.compareTo(MAXIMUM) > 0) {

            throw new IllegalArgumentException(
                LIFETIME_PREFIX + name + " lifetime cannot exceed " + MAXIMUM.toHours() + " hours.");
        }
    }
}
