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
import java.util.Set;

/**
 * How hard a password is to guess, on a {@code 0} to {@link #MAX} scale, estimated offline and without a dictionary.
 *
 * <p>
 * The estimate follows NIST SP 800-63B-4 (August 2025) and OWASP ASVS 5.0: length is what multiplies an attacker's
 * work, and no character class is ever required. A longer password scores higher; a second kind of character adds a
 * little; a script without letter case (kana, kanji, Hangul, Arabic) counts each letter twice, since its alphabet is
 * far larger; a password of fewer than {@value #MIN_DISTINCT} different characters, or one short unit repeated, is
 * held down however long it is. The blocklist and the pattern checks of the {@link PasswordPolicy} cover what a
 * count cannot see, so the score is a floor under them and not a replacement.
 * </p>
 *
 * <p>
 * Reading the scale: {@code 0} and {@code 1} are short, {@code 2} is the 15-character minimum of one kind of
 * character (fifteen plain lower-case letters), {@code 3} is safe to accept (eighteen plain letters, or fifteen with
 * two kinds of character) and {@code 4} is long (22 or more).
 * </p>
 *
 * {@snippet :
 *
 * int score = PasswordScore.of("purple giraffe tiger");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PasswordScore {

    /** The highest score. */
    public static final int MAX = 4;

    /** Fewer different characters than this hold the score down, however long the password. */
    private static final int MIN_DISTINCT = 8;

    /** The score a password of too few different characters cannot pass. */
    private static final int LOW_VARIETY_CAP = 2;

    /** The effective length that earns the score {@code 4}. */
    private static final int VERY_STRONG_LENGTH = 22;

    /** The effective length that earns the score {@code 3}. */
    private static final int STRONG_LENGTH = 18;

    /** The effective length that earns the score {@code 2}: the minimum of the policy. */
    private static final int MINIMUM_LENGTH = PasswordPolicy.MIN_LENGTH;

    /** The effective length that earns the score {@code 1}. */
    private static final int SHORT_LENGTH = 11;

    /** The kinds of character that earn the bonus. */
    private static final int VARIETY_BONUS_AT = 2;

    /** The score taken from a password that is one unit repeated. */
    private static final int REPEATED_UNIT_PENALTY = 2;

    /**
     * The effective length that earns each score, from {@link #MAX} downwards; a shorter password scores nothing.
     */
    private static final int[] LENGTH_THRESHOLDS = {
        VERY_STRONG_LENGTH, STRONG_LENGTH, MINIMUM_LENGTH, SHORT_LENGTH
    };

    private PasswordScore() {

        // Not instantiable
    }

    /**
     * The score of a password, judged as submitted.
     *
     * @param  password the password.
     * @return          {@code 0} to {@value #MAX}.
     */
    public static int of(final String password) {

        final int[] points = password.codePoints().toArray();
        final int length = effectiveLength(points);
        int score = lengthScore(length);

        if (length >= MINIMUM_LENGTH && length < VERY_STRONG_LENGTH && kinds(points) >= VARIETY_BONUS_AT) {

            score++;
        }

        if (PasswordPatterns.isRepeatedUnit(password)) {

            score -= REPEATED_UNIT_PENALTY;
        }

        if (distinct(points) < MIN_DISTINCT) {

            score = Math.min(score, LOW_VARIETY_CAP);
        }
        return Math.clamp(score, 0, MAX);
    }

    private static int lengthScore(final int length) {

        for (int index = 0; index < LENGTH_THRESHOLDS.length; index++) {

            if (length >= LENGTH_THRESHOLDS[index]) {

                return MAX - index;
            }
        }
        return 0;
    }

    private static int effectiveLength(final int... points) {

        int length = 0;

        for (final int point: points) {

            length += weight(point);
        }
        return length;
    }

    private static int weight(final int point) {

        if (Character.isLetter(point)
            && !Character.isLowerCase(point)
            && !Character.isUpperCase(point)
            && !Character.isTitleCase(point)) {

            return 2;
        }
        return 1;
    }

    private static int distinct(final int... points) {

        final Set<Integer> seen = new HashSet<>();

        for (final int point: points) {

            seen.add(point);
        }
        return seen.size();
    }

    private static int kinds(final int... points) {

        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean other = false;

        for (final int point: points) {

            lower = lower || Character.isLowerCase(point);
            upper = upper || Character.isUpperCase(point);
            digit = digit || Character.isDigit(point);
            other = other || !Character.isLetterOrDigit(point);
        }
        return count(lower) + count(upper) + count(digit) + count(other);
    }

    private static int count(final boolean present) {

        if (present) {

            return 1;
        }
        return 0;
    }
}
