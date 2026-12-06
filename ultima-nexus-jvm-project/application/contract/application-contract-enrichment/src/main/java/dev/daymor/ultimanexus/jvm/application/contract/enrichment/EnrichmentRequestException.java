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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.io.Serial;
import java.util.List;
import java.util.Objects;

/**
 * A request naming a source or rows that cannot be enqueued or swept as asked; nothing was queued.
 *
 * <p>
 * The message is a fixed text per reason. The identifiers a source does not know are available through
 * {@link #ids()} for {@link Reason#UNKNOWN_ID}; they are never put into the message, so logging the exception does not
 * copy them.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     queue.enqueue("track-tags", List.of(trackId)).block();
 * } catch (EnrichmentRequestException refused) {
 *
 *     if (refused.reason() == EnrichmentRequestException.Reason.UNKNOWN_ID) {
 *
 *         // the track was deleted in the meantime
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EnrichmentRequestException extends IllegalArgumentException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Why the request was refused. */
    private final Reason refusal;

    /** The identifiers no row has, for {@link Reason#UNKNOWN_ID}; an array, so the exception stays serializable. */
    private final String[] unknownIds;

    private EnrichmentRequestException(final Reason why, final List<String> ids) {

        super(why.message());
        this.refusal = why;
        this.unknownIds = ids.toArray(String[]::new);
    }

    /**
     * Refuses a request for a reason that names no identifier.
     *
     * {@snippet :
     *
     * throw EnrichmentRequestException.of(EnrichmentRequestException.Reason.UNKNOWN_SOURCE);
     * }
     *
     * @param  reason why; not {@link Reason#UNKNOWN_ID}.
     * @return        the exception.
     */
    public static EnrichmentRequestException of(final Reason reason) {

        if (Objects.requireNonNull(reason, "reason") == Reason.UNKNOWN_ID) {

            throw new IllegalArgumentException("an unknown-id refusal names the identifiers");
        }
        return new EnrichmentRequestException(reason, List.of());
    }

    /**
     * Refuses a request naming identifiers no row has.
     *
     * {@snippet :
     *
     * throw EnrichmentRequestException.unknown(List.of("42"));
     * }
     *
     * @param  ids the identifiers no row has, not empty.
     * @return     the exception.
     */
    public static EnrichmentRequestException unknown(final List<String> ids) {

        if (ids.isEmpty()) {

            throw new IllegalArgumentException("an unknown-id refusal names at least one identifier");
        }
        return new EnrichmentRequestException(Reason.UNKNOWN_ID, ids);
    }

    /**
     * Returns why the request was refused.
     *
     * {@snippet :
     *
     * EnrichmentRequestException.Reason reason = refused.reason();
     * }
     *
     * @return the reason.
     */
    public Reason reason() {

        return refusal;
    }

    /**
     * Returns the identifiers no row has.
     *
     * {@snippet :
     *
     * List<String> missing = refused.ids();
     * }
     *
     * @return the identifiers for {@link Reason#UNKNOWN_ID}, empty otherwise.
     */
    public List<String> ids() {

        return List.of(unknownIds);
    }

    /**
     * Why an enqueue by identifier was refused.
     *
     * {@snippet :
     *
     * boolean missing = refused.reason() == EnrichmentRequestException.Reason.UNKNOWN_ID;
     * }
     */
    public enum Reason {

        /** No enrichment source has the name. */
        UNKNOWN_SOURCE("No enrichment source is named that."),

        /** An identifier is outside {@code [A-Za-z0-9._:@-]{1,100}}. */
        INVALID_ID("An identifier is outside [A-Za-z0-9._:@-]{1,100}."),

        /** More identifiers than one run of the source may queue ({@code batchSize * maxBatchesPerRun}). */
        TOO_MANY_IDS("More identifiers than one run of the source may queue."),

        /** The source has no row for some of the identifiers. */
        UNKNOWN_ID("The source has no row for some of the identifiers."),

        /** The source does not offer {@link Reprocessing}, so rows with a value cannot be redone. */
        NOT_REPROCESSABLE("The source does not offer reprocessing of rows that already have a value.");

        /** The fixed message. */
        private final String text;

        Reason(final String message) {

            this.text = message;
        }

        /**
         * Returns the fixed message of the reason.
         *
         * {@snippet :
         *
         * String text = EnrichmentRequestException.Reason.UNKNOWN_ID.message();
         * }
         *
         * @return the message.
         */
        public String message() {

            return text;
        }
    }
}
