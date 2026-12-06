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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.util.Arrays;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.RevertedRows;

/**
 * How a batch reads its rows when it runs: the rows still pending, or the named rows whatever their value, with or
 * without the rows an owner removed the value of.
 */
enum BatchMode {

    /** The rows that still lack a value, as the sweep and the enqueue by identifier queue them. */
    PENDING(""),

    /** The named rows, whatever their value, except those reverted by hand. */
    REPROCESS("f"),

    /** The named rows, whatever their value, including those reverted by hand. */
    REPROCESS_REVERTED("fr");

    /** The text that follows the version in a payload. */
    private final String marker;

    BatchMode(final String text) {

        this.marker = text;
    }

    String suffix() {

        return marker;
    }

    boolean reprocess() {

        return this != PENDING;
    }

    RevertedRows reverted() {

        if (this == REPROCESS_REVERTED) {

            return RevertedRows.INCLUDE;
        }
        return RevertedRows.LEAVE_OUT;
    }

    static BatchMode of(final RevertedRows reverted) {

        if (reverted == RevertedRows.INCLUDE) {

            return REPROCESS_REVERTED;
        }
        return REPROCESS;
    }

    static Optional<BatchMode> ofSuffix(final String text) {

        return Arrays.stream(values()).filter(mode -> mode.marker.equals(text)).findFirst();
    }
}
