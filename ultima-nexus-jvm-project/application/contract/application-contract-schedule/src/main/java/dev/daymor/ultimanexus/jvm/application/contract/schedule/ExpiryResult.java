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

import java.util.Map;

/**
 * What one purge run did.
 *
 * <p>
 * {@link #truncated()} says the run stopped at its batch limit with expired rows possibly left, so the next run
 * continues the work; an operator watching a backlog reads it to size the limits.
 * </p>
 *
 * {@snippet :
 *
 * ExpiryResult result = new ExpiryResult(2_500, 3, false);
 * }
 *
 * @param  deleted   how many rows the run deleted
 * @param  batches   how many delete statements the run issued
 * @param  truncated whether the run stopped at its batch limit rather than because nothing expired was left
 * @author           Malcolm Rozé
 * @see              ExpiryPolicy
 * @since            0.9.0
 */
public record ExpiryResult(long deleted, int batches, boolean truncated) implements RunReporting {

    /**
     * Canonical constructor rejecting negative counts.
     *
     * @param  deleted                  how many rows the run deleted
     * @param  batches                  how many delete statements the run issued
     * @param  truncated                whether the run stopped at its batch limit
     * @throws IllegalArgumentException when a count is negative
     */
    public ExpiryResult {

        if (deleted < 0 || batches < 0) {

            throw new IllegalArgumentException("The counts of an expiry result must not be negative.");
        }
    }

    /**
     * Describes the purge as the detail of a scheduled run: nothing expired, everything expired deleted, or a
     * backlog the batch limit stopped short of.
     *
     * @return the detail, with the counts {@code deleted} and {@code batches}.
     */
    @Override
    public ScheduleRunDetail runDetail() {

        return ScheduleRunDetail.of(reason(), Map.of("batches", (long) batches, "deleted", deleted));
    }

    private ScheduleRunDetail.Reason reason() {

        if (truncated) {

            return ScheduleRunDetail.Reason.PARTIAL;
        }

        if (deleted == 0) {

            return ScheduleRunDetail.Reason.NOTHING_PENDING;
        }
        return ScheduleRunDetail.Reason.COMPLETED;
    }
}
