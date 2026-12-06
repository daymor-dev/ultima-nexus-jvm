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

import org.jspecify.annotations.Nullable;

/**
 * Validates a single field of a cron expression.
 *
 * <p>
 * A field is a comma-separated list of parts; each part is a range — a
 * wildcard, a single value, or a {@code lower-upper} pair — optionally
 * followed by a {@code /step}. The day-of-month and day-of-week fields
 * additionally accept {@code ?}, and the {@code L}, {@code W}, and {@code #}
 * tokens that name the last day, the nearest weekday, and the nth weekday of
 * the month.
 * </p>
 *
 * {@snippet :
 *
 * String problem = CronFieldSyntax.validate("9-17", CronFieldSyntax.HOUR_INDEX);
 * }
 *
 * @author Malcolm Rozé
 * @see    CronSyntax
 * @since  0.9.0
 */
final class CronFieldSyntax {

    /** The zero-based index of the day-of-month field. */
    static final int DAY_OF_MONTH_INDEX = 3;

    /** The zero-based index of the month field. */
    static final int MONTH_INDEX = 4;

    /** The zero-based index of the day-of-week field. */
    static final int DAY_OF_WEEK_INDEX = 5;

    /** The three-letter month names accepted in the month field. */
    private static final List<String> MONTH_NAMES
        = List.of("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC");

    /** The three-letter day names accepted in the day-of-week field. */
    private static final List<String> DAY_NAMES = List.of("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT");

    /** The per-field lower bounds, indexed as the fields appear in the expression. */
    private static final int[] MIN_VALUES = {
        0, 0, 0, 1, 1, 0
    };

    /** The per-field upper bounds, indexed as the fields appear in the expression. */
    private static final int[] MAX_VALUES = {
        59, 59, 23, 31, 12, 7
    };

    /** The largest number of digits any cron value carries. */
    private static final int MAX_VALUE_DIGITS = 2;

    private CronFieldSyntax() {

        // Not instantiable
    }

    /**
     * Returns a description of what is wrong with {@code field}, or
     * {@code null} when it is well formed.
     *
     * @param  field the field text to check
     * @param  index the zero-based position of the field in the expression
     * @return       the problem description, or {@code null} when valid.
     */
    @Nullable
    static String validate(final String field, final int index) {

        for (final String part: field.split(",", -1)) {

            final String problem = validatePart(part, index);

            if (problem != null) {

                return problem;
            }
        }
        return null;
    }

    @Nullable
    private static String validatePart(final String part, final int index) {

        if (part.isEmpty()) {

            return "it has an empty entry in a comma-separated list";
        }
        final int stepAt = part.indexOf('/');

        if (stepAt < 0) {

            return validateRange(part, index);
        }
        return validateSteppedPart(part, stepAt, index);
    }

    @Nullable
    private static String validateSteppedPart(final String part, final int stepAt, final int index) {

        final String step = part.substring(stepAt + 1);

        if (step.isEmpty()) {

            return "'" + part + "' has no step value after '/'";
        }

        if (!isPositiveNumber(step)) {

            return "'" + step + "' is not a positive step value";
        }
        return validateRange(part.substring(0, stepAt), index);
    }

    @Nullable
    private static String validateRange(final String range, final int index) {

        final boolean wildcard = "*".equals(range) || "?".equals(range) && isDayField(index);

        if (wildcard || isLastOrWeekdayToken(range, index)) {

            return null;
        }
        final int hyphenAt = range.indexOf('-', 1);

        if (hyphenAt < 0) {

            return validateValue(range, index);
        }
        return validateBounds(range.substring(0, hyphenAt), range.substring(hyphenAt + 1), index);
    }

    @Nullable
    private static String validateBounds(final String lower, final String upper, final int index) {

        final String lowerProblem = validateValue(lower, index);

        if (lowerProblem != null) {

            return lowerProblem;
        }
        return validateValue(upper, index);
    }

    private static boolean isDayField(final int index) {

        return index == DAY_OF_MONTH_INDEX || index == DAY_OF_WEEK_INDEX;
    }

    private static boolean isLastOrWeekdayToken(final String range, final int index) {

        final String upper = range.toUpperCase(Locale.ROOT);

        if (index == DAY_OF_MONTH_INDEX) {

            return isDayOfMonthToken(upper);
        }

        if (index == DAY_OF_WEEK_INDEX) {

            return upper.endsWith("L") && isDayValue(dropLast(upper))
                || upper.indexOf('#') > 0 && isNthDayOfWeek(upper);
        }
        return false;
    }

    private static boolean isDayOfMonthToken(final String upper) {

        return "L".equals(upper)
            || "LW".equals(upper)
            || upper.endsWith("W") && isNumber(dropLast(upper))
            || upper.startsWith("L-") && isNumber(upper.substring(2));
    }

    private static boolean isNthDayOfWeek(final String upper) {

        final int hashAt = upper.indexOf('#');
        return isDayValue(upper.substring(0, hashAt)) && isPositiveNumber(upper.substring(hashAt + 1));
    }

    private static boolean isDayValue(final String value) {

        return validateValue(value, DAY_OF_WEEK_INDEX) == null;
    }

    private static String dropLast(final String value) {

        return value.substring(0, value.length() - 1);
    }

    @Nullable
    private static String validateValue(final String value, final int index) {

        if (value.isEmpty()) {

            return "it has an empty value";
        }

        if (isAcceptedName(value, index)) {

            return null;
        }
        return validateNumericValue(value, index);
    }

    private static boolean isAcceptedName(final String value, final int index) {

        final String upper = value.toUpperCase(Locale.ROOT);
        return index == MONTH_INDEX && MONTH_NAMES.contains(upper)
            || index == DAY_OF_WEEK_INDEX && DAY_NAMES.contains(upper);
    }

    @Nullable
    private static String validateNumericValue(final String value, final int index) {

        if (!isNumber(value)) {

            return "'" + value + "' is not a number or a name this field accepts";
        }
        final int parsed = Integer.parseInt(value);

        if (parsed < MIN_VALUES[index] || parsed > MAX_VALUES[index]) {

            return "'" + value + "' is outside the allowed range " + MIN_VALUES[index] + "-" + MAX_VALUES[index];
        }
        return null;
    }

    private static boolean isNumber(final String value) {

        if (value.isEmpty() || value.length() > MAX_VALUE_DIGITS) {

            return false;
        }

        for (int index = 0; index < value.length(); index++) {

            if (!Character.isDigit(value.charAt(index))) {

                return false;
            }
        }
        return true;
    }

    private static boolean isPositiveNumber(final String value) {

        return isNumber(value) && Integer.parseInt(value) > 0;
    }
}
