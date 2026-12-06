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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.Locale;
import java.util.Map;

/**
 * Reads a data-size string such as {@code "10MB"} into a byte count.
 *
 * <p>
 * Resolved while generating rather than at runtime: the value is a compile-time
 * constant, so a malformed one should fail the build with the declaration in
 * hand instead of throwing on the first upload. The generated code then carries
 * a plain number and needs no parser of its own.
 * </p>
 *
 * <p>
 * Units are binary multiples, matching Spring's {@code DataSize}: {@code KB} is
 * 1024 bytes, not 1000. A bare number is bytes. An empty value means no ceiling
 * was declared.
 * </p>
 *
 * {@snippet :
 *
 * long ceiling = DataSizeLiteral.toBytes("10MB"); // 10485760
 *
 * long none = DataSizeLiteral.toBytes("");        // 0
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFileConfig
 * @since  0.9.0
 */
public final class DataSizeLiteral {

    /** Reported when no ceiling was declared. */
    public static final long UNBOUNDED = 0L;

    /** Bytes per binary multiple, longest suffix first so {@code KB} wins over {@code B}. */
    private static final Map<String, Long> UNITS = Map.of("TB", 1024L * 1024L * 1024L * 1024L, "GB",
        1024L * 1024L * 1024L, "MB", 1024L * 1024L, "KB", 1024L, "B", 1L);

    /** Suffixes in match order; a two-letter unit must be tried before {@code B}. */
    private static final String[] ORDERED_UNITS = {
        "TB", "GB", "MB", "KB", "B"
    };

    private DataSizeLiteral() {

        // Not instantiable
    }

    /**
     * Converts a data-size string to a byte count.
     *
     * @param  value                    the declared size, empty when none was declared.
     * @return                          the byte count, or {@link #UNBOUNDED} when nothing was declared.
     * @throws IllegalArgumentException when the value is not a data size.
     */
    public static long toBytes(final String value) {

        final String trimmed = value.trim().toUpperCase(Locale.ROOT);

        if (trimmed.isEmpty()) {

            return UNBOUNDED;
        }

        for (final String unit: ORDERED_UNITS) {

            if (trimmed.endsWith(unit)) {

                return scaled(trimmed.substring(0, trimmed.length() - unit.length()).trim(), UNITS.get(unit), value);
            }
        }

        return scaled(trimmed, 1L, value);
    }

    private static long scaled(final String amount, final long unitBytes, final String original) {

        try {

            return Long.parseLong(amount) * unitBytes;
        } catch (final NumberFormatException malformed) {

            throw new IllegalArgumentException("'"
                + original
                + "' is not a data size. Write a number optionally followed by B, KB, MB, GB or TB, as in \"10MB\".",
                malformed);
        }
    }
}
