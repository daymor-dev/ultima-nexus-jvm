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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A lawful reason some of a subject's data must survive an erasure.
 *
 * <p>
 * An erasure request is not unconditional: a controller may be separately
 * obliged to retain records — tax law commonly requires invoices for seven
 * to ten years, and data under active litigation must be preserved. A legal
 * hold declares one such obligation, and the erasure honours it by leaving
 * that entity's rows in place.
 * </p>
 *
 * <p>
 * The {@code reason} is what makes the retention defensible. A regulator
 * asking why data survived an erasure request must be able to tell a lawful
 * retention from a failure to delete, so the reason is required rather than
 * optional, and it is reported back to the caller rather than logged and
 * forgotten.
 * </p>
 *
 * {@snippet :
 *
 * // "This customer's invoices are under tax retention until 2033."
 * LegalHold hold = LegalHold.until("Invoice", "tax-retention", Instant.parse("2033-01-01T00:00:00Z"));
 * }
 *
 * @param  entityType the simple name of the entity whose rows are
 *                    retained, never {@code null} or blank.
 * @param  reason     why retention is lawful, never {@code null} or blank —
 *                    reported to the caller and auditable.
 * @param  until      when the obligation lapses, or {@code null} when it is
 *                    open-ended (an unresolved investigation).
 * @author            Malcolm Rozé
 * @see               LegalHoldPort
 * @see               ErasureReport
 * @since             0.9.0
 */
public record LegalHold(String entityType, String reason, @Nullable Instant until) {

    /**
     * Creates a legal hold, rejecting a {@code null} or blank entity type
     * or reason.
     *
     * @param entityType the retained entity's simple name.
     * @param reason     why the retention is lawful.
     * @param until      when the obligation lapses, or {@code null}.
     */
    public LegalHold {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(reason, "reason");

        if (entityType.isBlank()) {

            throw new IllegalArgumentException("entityType must not be blank");
        }

        if (reason.isBlank()) {

            // A hold with no stated reason is indistinguishable from a failure to erase, which is exactly the
            // distinction a regulator asks the controller to demonstrate.
            throw new IllegalArgumentException("reason must not be blank — a hold must state why retention is lawful");
        }
    }

    /**
     * Creates a hold that lapses at a known instant.
     *
     * @param  entityType the retained entity's simple name.
     * @param  reason     why the retention is lawful.
     * @param  until      when the obligation lapses.
     * @return            the legal hold.
     */
    public static LegalHold until(final String entityType, final String reason, final Instant until) {

        return new LegalHold(entityType, reason, Objects.requireNonNull(until, "until"));
    }

    /**
     * Creates an open-ended hold, for an obligation with no known end —
     * an unresolved investigation, an ongoing claim.
     *
     * @param  entityType the retained entity's simple name.
     * @param  reason     why the retention is lawful.
     * @return            the legal hold, with no lapse instant.
     */
    public static LegalHold openEnded(final String entityType, final String reason) {

        return new LegalHold(entityType, reason, null);
    }

    /**
     * Returns whether the obligation is still in force at the given
     * instant.
     *
     * <p>
     * An open-ended hold is always in force: it lapses when the
     * application stops declaring it, not on a date.
     * </p>
     *
     * @param  instant the instant to test, typically the erasure's.
     * @return         {@code true} when the hold still applies.
     */
    public boolean appliesAt(final Instant instant) {

        Objects.requireNonNull(instant, "instant");
        return until == null || instant.isBefore(until);
    }
}
