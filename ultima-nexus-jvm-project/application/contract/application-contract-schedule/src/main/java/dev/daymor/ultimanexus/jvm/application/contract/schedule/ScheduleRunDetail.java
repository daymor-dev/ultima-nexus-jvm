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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Instant;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * What a run did, in a shape an operator screen and a client can show without knowing the task.
 *
 * <p>
 * A run that ends {@link ScheduleOutcome#SUCCEEDED} says only that nothing threw; it cannot tell "queued 40 rows"
 * from "found nothing to do". The detail answers that. It has a stable machine-readable part, the {@link Reason}
 * and the named {@link #counts() counts} (for example {@code queued}, {@code skipped}, {@code deleted}), and a
 * human part, the {@link #messageKey() message key} a screen resolves in its own language. The framework ships the
 * wording of the default keys in English, French and Japanese; a task with its own wording passes its own key, for
 * example {@code sample.tags.every-track-tagged}.
 * </p>
 *
 * <p>
 * The detail is bounded so a task cannot grow a response or a record without limit: at most
 * {@value #MAX_COUNTS} counts, each named by a short alphanumeric key and never negative. It carries no row, no
 * identifier and no value of the application's data.
 * </p>
 *
 * {@snippet :
 *
 * ScheduleRunDetail detail = ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, Map.of("queued", 40L));
 *
 * ScheduleRunDetail nothing = ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, Map.of());
 * }
 *
 * @param  reason     why the run ended as it did.
 * @param  messageKey the key of the sentence that says it, resolved by the screen.
 * @param  counts     the named counts, sorted by name.
 * @param  resumeAt   when the work can continue, set when the reason is {@link Reason#QUOTA_EXHAUSTED}.
 * @author            Malcolm Rozé
 * @see               RunReporting
 * @see               ScheduleRun#detail()
 * @since             0.9.0
 */
public record ScheduleRunDetail(Reason reason, String messageKey, Map<String, Long> counts, @Nullable Instant resumeAt)
    implements RunReporting {

    /** The most counts a detail carries. */
    public static final int MAX_COUNTS = 16;

    /** The prefix of the message keys the framework ships wording for. */
    public static final String KEY_PREFIX = "ultima-nexus.schedule.run.";

    /** What a count name looks like: a lower-case start, then letters and digits, so it is a safe JSON key. */
    private static final Pattern COUNT_NAME = Pattern.compile("[a-z][A-Za-z0-9]{0,31}");

    /** What a message key looks like: dotted, dashed or underscored lower-case words. */
    private static final Pattern MESSAGE_KEY = Pattern.compile("[a-z][a-z0-9._-]{0,127}");

    /**
     * Validates the components and copies the counts.
     *
     * @param  reason                   why the run ended as it did.
     * @param  messageKey               the key of the sentence that says it.
     * @param  counts                   the named counts.
     * @param  resumeAt                 when the work can continue.
     * @throws IllegalArgumentException when the key or a count name is malformed, a count is negative or there are
     *                                  more than {@value #MAX_COUNTS} counts
     */
    public ScheduleRunDetail {

        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(messageKey, "messageKey");
        Objects.requireNonNull(counts, "counts");

        if (!MESSAGE_KEY.matcher(messageKey).matches()) {

            throw new IllegalArgumentException("The message key of a run detail must match " + MESSAGE_KEY + ".");
        }

        if (counts.size() > MAX_COUNTS) {

            throw new IllegalArgumentException("A run detail carries at most " + MAX_COUNTS + " counts.");
        }
        final Map<String, Long> sorted = new TreeMap<>();

        counts.forEach((name, count) -> sorted.put(checked(name), nonNegative(name, count)));
        counts = Collections.unmodifiableMap(sorted);
    }

    /**
     * Creates the detail of a reason with the framework's wording for it.
     *
     * @param  reason the reason.
     * @param  counts the named counts.
     * @return        the detail.
     */
    public static ScheduleRunDetail of(final Reason reason, final Map<String, Long> counts) {

        return new ScheduleRunDetail(reason, reason.messageKey(), counts, null);
    }

    /**
     * Creates the detail of a reason with the application's own wording for it.
     *
     * @param  reason     the reason.
     * @param  messageKey the key of the sentence the screen resolves.
     * @param  counts     the named counts.
     * @return            the detail.
     */
    public static ScheduleRunDetail of(final Reason reason, final String messageKey, final Map<String, Long> counts) {

        return new ScheduleRunDetail(reason, messageKey, counts, null);
    }

    /**
     * Creates the detail of a run that stopped because a quota is spent.
     *
     * @param  counts   the named counts.
     * @param  resumeAt when the quota opens again, {@code null} when unknown.
     * @return          the detail.
     */
    public static ScheduleRunDetail quotaExhausted(final Map<String, Long> counts, final @Nullable Instant resumeAt) {

        return new ScheduleRunDetail(Reason.QUOTA_EXHAUSTED, Reason.QUOTA_EXHAUSTED.messageKey(), counts, resumeAt);
    }

    /**
     * Returns itself, so a detail can be emitted by a task directly.
     *
     * @return this detail.
     */
    @Override
    public ScheduleRunDetail runDetail() {

        return this;
    }

    /**
     * Combines the details of the parts of one run, such as one sweep per tenant.
     *
     * <p>
     * The counts are added. The reason is the one that matters most to an operator, in the order of
     * {@link Reason}: a spent quota or a pause is shown even when another part did work, and the counts still show
     * that work. The message key follows the winning reason, the earlier detail winning a tie, and the resume
     * moment is the earliest of those given.
     * </p>
     *
     * @param  other the detail of another part.
     * @return       the combined detail.
     */
    public ScheduleRunDetail merge(final ScheduleRunDetail other) {

        Objects.requireNonNull(other, "other");
        final ScheduleRunDetail winner = winnerOver(other);
        final Map<String, Long> sum = new TreeMap<>(counts);

        other.counts.forEach((name, count) -> sum.merge(name, count, Math::addExact));
        return new ScheduleRunDetail(winner.reason, winner.messageKey, sum, earliest(resumeAt, other.resumeAt));
    }

    private ScheduleRunDetail winnerOver(final ScheduleRunDetail other) {

        if (other.reason.compareTo(reason) > 0) {

            return other;
        }
        return this;
    }

    private static @Nullable Instant earliest(final @Nullable Instant first, final @Nullable Instant second) {

        if (first == null) {

            return second;
        }

        if (second != null && second.isBefore(first)) {

            return second;
        }
        return first;
    }

    private static String checked(final String name) {

        if (!COUNT_NAME.matcher(name).matches()) {

            throw new IllegalArgumentException("A count name of a run detail must match " + COUNT_NAME + ".");
        }
        return name;
    }

    private static long nonNegative(final String name, final Long count) {

        if (count < 0) {

            throw new IllegalArgumentException("The count '" + name + "' of a run detail must not be negative.");
        }
        return count;
    }

    /**
     * Why a run ended as it did.
     *
     * <p>
     * The order is the order {@link #merge} ranks them in, from the least to the most worth an operator's
     * attention.
     * </p>
     */
    public enum Reason {

        /** The run looked and found nothing to do. */
        NOTHING_PENDING,

        /** The run did its work. */
        COMPLETED,

        /** The run did part of its work and stopped at a limit, so the next run continues. */
        PARTIAL,

        /** The work is switched off, so nothing was read or changed. */
        PAUSED,

        /** A quota is spent, so nothing more was done until it opens again. */
        QUOTA_EXHAUSTED;

        /**
         * Returns the key of the framework's sentence for this reason.
         *
         * @return the key, {@code ultima-nexus.schedule.run.} then the reason in lower case with dashes.
         */
        public String messageKey() {

            return KEY_PREFIX + name().toLowerCase(Locale.ROOT).replace('_', '-');
        }
    }
}
