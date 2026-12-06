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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The day boundaries of the provider's reset zone.
 */
final class ResetCalendar {

    private ResetCalendar() {

        // Not instantiable
    }

    static LocalDate dayOf(final Instant instant, final ZoneId zone) {

        return instant.atZone(zone).toLocalDate();
    }

    static Instant nextMidnight(final Instant instant, final ZoneId zone) {

        return instant.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant();
    }
}
