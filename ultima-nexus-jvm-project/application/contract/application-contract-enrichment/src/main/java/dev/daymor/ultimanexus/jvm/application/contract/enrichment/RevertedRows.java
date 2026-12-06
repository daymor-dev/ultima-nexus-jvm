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

/**
 * Whether a read for reprocessing includes the rows whose AI value an owner removed by hand.
 *
 * <p>
 * Leaving them out is the default of every request: an owner's removal is never silently undone, only by the explicit
 * {@link #INCLUDE}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<TrackFacts> rows = reprocessing.rows(ids, RevertedRows.LEAVE_OUT);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum RevertedRows {

    /** Rows whose AI value was removed by hand are not read. */
    LEAVE_OUT,

    /** Rows whose AI value was removed by hand are read too, because the caller asked for it explicitly. */
    INCLUDE
}
