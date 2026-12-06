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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The patterns that make a long password easy to guess: a run of one character, a run of consecutive characters,
 * a walk along a keyboard row, and one short unit repeated.
 *
 * {@snippet :
 *
 * boolean guessable = PasswordPatterns.hasLongRepeat("aaaaaaaaaaaaaaaa");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PasswordPatterns {

    /** The longest run of one character accepted. */
    private static final int MAX_REPEAT_RUN = 3;

    /** The longest run of consecutive characters accepted. */
    private static final int MAX_SEQUENCE_RUN = 4;

    /** The shortest keyboard walk refused wherever it appears. */
    private static final int MIN_WALK = 5;

    /** The shortest keyboard walk considered at all. */
    private static final int SHORT_WALK = 4;

    /** The keyboard rows, walked in both directions. */
    private static final String[] KEYBOARD_ROWS = {
        "qwertyuiop", "asdfghjkl", "zxcvbnm", "azertyuiop", "qwertzuiop"
    };

    /** Every walk along a row, forwards and backwards. */
    private static final Set<String> KEYBOARD_WALKS = keyboardWalks();

    private PasswordPatterns() {

        // Not instantiable
    }

    /**
     * Whether one character repeats more than three times in a row.
     *
     * @param  password the password.
     * @return          {@code true} for a long run.
     */
    static boolean hasLongRepeat(final String password) {

        int run = 1;

        for (int index = 1; index < password.length(); index++) {

            if (password.charAt(index) == password.charAt(index - 1)) {

                run++;
            } else {

                run = 1;
            }

            if (run > MAX_REPEAT_RUN) {

                return true;
            }
        }
        return false;
    }

    /**
     * Whether more than four consecutive characters ascend or descend by one.
     *
     * @param  password the password.
     * @return          {@code true} for a long sequence.
     */
    static boolean hasSequence(final String password) {

        final String normalised = password.toLowerCase(Locale.ROOT);
        int ascending = 1;
        int descending = 1;

        for (int index = 1; index < normalised.length(); index++) {

            final int delta = normalised.charAt(index) - normalised.charAt(index - 1);

            ascending = nextRun(ascending, delta == 1);
            descending = nextRun(descending, delta == -1);

            if (ascending > MAX_SEQUENCE_RUN || descending > MAX_SEQUENCE_RUN) {

                return true;
            }
        }
        return false;
    }

    /**
     * Whether the password walks along a keyboard row: a walk of five keys anywhere, or of four keys when it is
     * most of the password.
     *
     * @param  password the password.
     * @return          {@code true} for a keyboard walk.
     */
    static boolean hasKeyboardWalk(final String password) {

        final String normalised = password.toLowerCase(Locale.ROOT);

        return KEYBOARD_WALKS.stream().anyMatch(walk -> refuses(walk, normalised));
    }

    /**
     * Whether the whole password is one shorter unit repeated, which is no harder to guess than the unit.
     *
     * @param  password the password.
     * @return          {@code true} when it is a repeated unit.
     */
    static boolean isRepeatedUnit(final String password) {

        final int length = password.length();

        for (int unit = 1; unit <= length / 2; unit++) {

            if (length % unit == 0 && repeatsEvery(password, unit)) {

                return true;
            }
        }
        return false;
    }

    private static int nextRun(final int run, final boolean continues) {

        if (continues) {

            return run + 1;
        }
        return 1;
    }

    private static boolean refuses(final String walk, final String normalised) {

        if (!normalised.contains(walk)) {

            return false;
        }
        return walk.length() >= MIN_WALK || walk.length() * 2 >= normalised.length();
    }

    private static boolean repeatsEvery(final String password, final int unit) {

        for (int index = unit; index < password.length(); index += unit) {

            if (!password.regionMatches(index, password, 0, unit)) {

                return false;
            }
        }
        return true;
    }

    private static Set<String> keyboardWalks() {

        final Set<String> walks = new HashSet<>();

        for (final String row: KEYBOARD_ROWS) {

            for (int length = SHORT_WALK; length <= row.length(); length++) {

                for (int start = 0; start + length <= row.length(); start++) {

                    final String walk = row.substring(start, start + length);

                    walks.add(walk);
                    walks.add(new StringBuilder(walk).reverse().toString());
                }
            }
        }
        return Set.copyOf(walks);
    }
}
