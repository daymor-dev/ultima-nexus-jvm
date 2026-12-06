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

package dev.daymor.ultimanexus.jvm.processor.common.schedule;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Validates a six-field cron expression using only JDK types.
 *
 * <p>
 * The annotation processor cannot depend on the scheduling backend, so the
 * grammar is checked here rather than by the runtime parser. Validation is
 * deliberately conservative: it rejects what the runtime would certainly
 * reject — the wrong number of fields, an unknown macro, an out-of-range
 * number, a malformed range or step — and accepts everything else. A rare
 * expression that passes here and fails at startup is a better outcome than a
 * valid expression rejected at build time, so the checks err towards
 * acceptance.
 * </p>
 *
 * <p>
 * The six fields are, in order: second, minute, hour, day-of-month, month,
 * day-of-week. Day-of-week accepts {@code 0}-{@code 7} (both {@code 0} and
 * {@code 7} being Sunday) as well as the three-letter English day names, and
 * month accepts {@code 1}-{@code 12} or the three-letter English month names.
 * A macro such as {@code @daily} stands in for a whole expression.
 * </p>
 *
 * {@snippet :
 *
 * String problem = CronSyntax.validate("0 0 2 * * *");
 *
 * if (problem != null) {
 *
 *     messager.printMessage(Diagnostic.Kind.ERROR, problem, element);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CronFieldSyntax
 * @since  0.9.0
 */
public final class CronSyntax {

    /** The number of fields a non-macro cron expression carries. */
    private static final int FIELD_COUNT = 6;

    /** The character a macro expression starts with. */
    private static final char MACRO_PREFIX = '@';

    /** The macros the runtime expands before parsing. */
    private static final Set<String> MACROS
        = Set.of("@yearly", "@annually", "@monthly", "@weekly", "@daily", "@midnight", "@hourly");

    /** The human-readable field names used in diagnostics, in expression order. */
    private static final List<String> FIELD_NAMES
        = List.of("second", "minute", "hour", "day-of-month", "month", "day-of-week");

    private CronSyntax() {

        // Not instantiable
    }

    /**
     * Returns a description of what is wrong with {@code expression}, or
     * {@code null} when it is well formed.
     *
     * @param  expression the cron expression to check
     * @return            the problem description, or {@code null} when valid.
     */
    @Nullable
    public static String validate(@Nullable final String expression) {

        if (expression == null || expression.isBlank()) {

            return "a cron expression must not be empty";
        }
        final String trimmed = expression.trim();

        if (trimmed.charAt(0) == MACRO_PREFIX) {

            return validateMacro(trimmed);
        }
        return validateFields(trimmed);
    }

    @Nullable
    private static String validateMacro(final String trimmed) {

        if (MACROS.contains(trimmed.toLowerCase(Locale.ROOT))) {

            return null;
        }
        return "'" + trimmed + "' is not a known cron macro; expected one of " + MACROS.stream().sorted().toList();
    }

    @Nullable
    private static String validateFields(final String trimmed) {

        final List<String> fields = List.of(trimmed.split("\\s+"));

        if (fields.size() != FIELD_COUNT) {

            return "a cron expression must have exactly "
                + FIELD_COUNT
                + " space-separated fields (second minute hour day-of-month month day-of-week) but '"
                + trimmed
                + "' has "
                + fields.size();
        }
        return firstFieldProblem(fields);
    }

    @Nullable
    private static String firstFieldProblem(final List<String> fields) {

        for (int index = 0; index < FIELD_COUNT; index++) {

            final String problem = CronFieldSyntax.validate(fields.get(index), index);

            if (problem != null) {

                return "the " + FIELD_NAMES.get(index) + " field of the cron expression is invalid: " + problem;
            }
        }
        return null;
    }
}
