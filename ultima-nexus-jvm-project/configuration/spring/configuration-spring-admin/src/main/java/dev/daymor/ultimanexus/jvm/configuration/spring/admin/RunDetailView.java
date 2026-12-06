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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

/**
 * What a run did, as an operator sees it: a stable reason and counts for a program, a message key for a screen.
 *
 * <p>
 * The shape is the same on the run-now answer and on the last run of the listing, and the same on the servlet and the
 * reactive stack. It holds counts and a reason only: no row, no identifier and no value of the application's data.
 * </p>
 *
 * {@snippet :
 *
 * // "detail": {"reason":"NOTHING_PENDING","messageKey":"ultima-nexus.schedule.run.nothing-pending",
 * // "counts":{"batches":0,"queued":0},"resumeAt":null}
 * }
 *
 * @param  reason     {@code NOTHING_PENDING}, {@code COMPLETED}, {@code PARTIAL}, {@code PAUSED} or
 *                    {@code QUOTA_EXHAUSTED}.
 * @param  messageKey the key of the sentence a screen resolves in the user's language.
 * @param  counts     the named counts of the run, sorted by name.
 * @param  resumeAt   when the work can continue, ISO-8601 in UTC, set only for {@code QUOTA_EXHAUSTED}.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record RunDetailView(String reason, String messageKey, Map<String, Long> counts, @Nullable String resumeAt) {

    /**
     * Copies the counts, sorted by name.
     *
     * @param reason     the reason.
     * @param messageKey the message key.
     * @param counts     the counts.
     * @param resumeAt   when the work can continue.
     */
    public RunDetailView {

        counts = Collections.unmodifiableMap(new TreeMap<>(counts));
    }

    /**
     * Creates the view of a detail.
     *
     * @param  detail what the run reported.
     * @return        the view.
     */
    static RunDetailView of(final ScheduleRunDetail detail) {

        final @Nullable Instant resumeAt = detail.resumeAt();
        @Nullable
        String resume = null;

        if (resumeAt != null) {

            resume = resumeAt.toString();
        }
        return new RunDetailView(detail.reason().name(), detail.messageKey(), detail.counts(), resume);
    }
}
