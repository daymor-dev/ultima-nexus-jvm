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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * The temporal type of the column an expiry purge compares against, which decides the form of the cutoff it binds.
 *
 * <p>
 * A column holding a point on the time line ({@link #INSTANT}, {@link #OFFSET_DATE_TIME}) is compared against the
 * cutoff as an offset date-time in UTC, which every JDBC and R2DBC driver binds to a timestamp-with-time-zone column.
 * A column holding a local value ({@link #LOCAL_DATE_TIME}, {@link #LOCAL_DATE}) carries no zone of its own, so the
 * cutoff is read in the zone the application wrote it in.
 * </p>
 *
 * {@snippet :
 *
 * Object cutoff = ExpiryColumn.INSTANT.cutoff(Instant.now(), ZoneId.systemDefault());
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryTarget
 * @since  0.9.0
 */
public enum ExpiryColumn {

    /** A {@link Instant} column. */
    INSTANT,

    /** An {@link OffsetDateTime} column. */
    OFFSET_DATE_TIME,

    /** A {@link LocalDateTime} column. */
    LOCAL_DATE_TIME,

    /** A {@link LocalDate} column. */
    LOCAL_DATE;

    /**
     * Returns the value a statement binds to compare the column against {@code moment}.
     *
     * @param  moment the instant rows older than are expired
     * @param  zone   the zone a local column is read in
     * @return        the cutoff in the form of the column.
     */
    public Object cutoff(final Instant moment, final ZoneId zone) {

        return switch (this) {

            case INSTANT, OFFSET_DATE_TIME -> OffsetDateTime.ofInstant(moment, ZoneOffset.UTC);
            case LOCAL_DATE_TIME -> LocalDateTime.ofInstant(moment, zone);
            case LOCAL_DATE -> LocalDate.ofInstant(moment, zone);
        };
    }
}
