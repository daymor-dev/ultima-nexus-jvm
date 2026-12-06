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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.account.PasswordBlocklist;

/**
 * Judges a new password the way NIST SP 800-63B-4 and OWASP ASVS 5.0 ask: by length and by what is known to be
 * guessable, never by composition.
 *
 * <p>
 * A password needs at least 15 characters (the single-factor minimum) and at most 200, counted in Unicode code
 * points and never truncated. It may use any character, and no mix of letters, digits or symbols is demanded. It
 * is refused when the blocklist knows it, when it is a run of one character, a run of consecutive characters, a
 * keyboard walk or one unit repeated, or when it contains the account's own name or address. The password is judged
 * exactly as submitted: it is not trimmed and not case-folded, so a space counts as the character it is.
 * </p>
 *
 * <p>
 * Length alone does not make a password hard to guess, so a guessability score ({@link PasswordScore}, {@code 0} to
 * {@code 4}) must also reach a minimum, {@value #DEFAULT_MIN_SCORE} unless set otherwise: fifteen plain lower-case
 * letters are refused as {@link Violation#TOO_GUESSABLE}, eighteen are accepted, and fifteen with a second kind of
 * character are accepted. No class of character is ever required. A minimum of {@code 0} switches the gate off.
 * </p>
 *
 * <p>
 * A rejection says which rule failed, so the person can fix it: the reason is the point of the check.
 * </p>
 *
 * {@snippet :
 *
 * PasswordPolicy policy = PasswordPolicy.withBundledBlocklist();
 *
 * List<PasswordPolicy.Violation> problems = policy.violations(submitted, List.of(username, email));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PasswordPolicy {

    /** The fewest characters a password may have. */
    public static final int MIN_LENGTH = 15;

    /** The most characters a password may have, so a hash is never asked to digest a book. */
    public static final int MAX_LENGTH = 200;

    /** The guessability score a password must reach unless the policy is told otherwise. */
    public static final int DEFAULT_MIN_SCORE = 3;

    /** The shortest piece of the account's own details that a password may not contain. */
    private static final int CONTEXT_MIN_LENGTH = 4;

    /** Closes the sentences about length. */
    private static final String CHARACTERS = " characters.";

    /** Decides whether a password is known to be too common. */
    private final PasswordBlocklist blocklist;

    /** The guessability score a password must reach; {@code 0} disables the gate. */
    private final int minScore;

    /**
     * Creates the policy with the default guessability gate.
     *
     * @param blocklist decides whether a password is known to be too common.
     */
    public PasswordPolicy(final PasswordBlocklist blocklist) {

        this(blocklist, DEFAULT_MIN_SCORE);
    }

    /**
     * Creates the policy.
     *
     * @param  blocklist                decides whether a password is known to be too common.
     * @param  minScore                 the guessability score a password must reach, {@code 0} to
     *                                  {@value PasswordScore#MAX}; {@code 0} disables the gate.
     * @throws IllegalArgumentException when the minimum is outside that range.
     */
    public PasswordPolicy(final PasswordBlocklist blocklist, final int minScore) {

        if (minScore < 0 || minScore > PasswordScore.MAX) {

            throw new IllegalArgumentException(
                "The minimum password score must be 0 to " + PasswordScore.MAX + " but is " + minScore + ".");
        }
        this.blocklist = Objects.requireNonNull(blocklist, "blocklist");
        this.minScore = minScore;
    }

    /**
     * A policy over the list the module ships.
     *
     * {@snippet :
     *
     * PasswordPolicy policy = PasswordPolicy.withBundledBlocklist();
     * }
     *
     * @return the policy.
     */
    public static PasswordPolicy withBundledBlocklist() {

        return new PasswordPolicy(new BundledPasswordBlocklist());
    }

    /**
     * Every rule the password breaks.
     *
     * {@snippet :
     *
     * List<PasswordPolicy.Violation> problems = policy.violations(submitted, List.of("malcolm"));
     * }
     *
     * @param  password the password exactly as submitted.
     * @param  context  the account's own details, such as its username and address; a password containing one of
     *                  four characters or more is refused.
     * @return          the broken rules; empty when the password is acceptable.
     */
    public List<Violation> violations(final String password, final Collection<String> context) {

        final List<Violation> found = new ArrayList<>();
        final int length = password.codePointCount(0, password.length());

        if (length < MIN_LENGTH) {

            found.add(Violation.TOO_SHORT);
        }

        if (length > MAX_LENGTH) {

            found.add(Violation.TOO_LONG);
        }

        if (blocklist.blocks(password)) {

            found.add(Violation.BLOCKED);
        }

        found.addAll(patternViolations(password));

        if (containsContext(password, context)) {

            found.add(Violation.CONTAINS_ACCOUNT_DETAIL);
        }

        if (length >= MIN_LENGTH && length <= MAX_LENGTH && PasswordScore.of(password) < minScore) {

            found.add(Violation.TOO_GUESSABLE);
        }
        return List.copyOf(found);
    }

    /**
     * Whether the password breaks no rule.
     *
     * @param  password the password exactly as submitted.
     * @param  context  the account's own details.
     * @return          {@code true} when it is acceptable.
     */
    public boolean accepts(final String password, final Collection<String> context) {

        return violations(password, context).isEmpty();
    }

    private static List<Violation> patternViolations(final String password) {

        final List<Violation> found = new ArrayList<>();

        if (PasswordPatterns.hasLongRepeat(password) || PasswordPatterns.isRepeatedUnit(password)) {

            found.add(Violation.REPEATED);
        }

        if (PasswordPatterns.hasSequence(password) || PasswordPatterns.hasKeyboardWalk(password)) {

            found.add(Violation.PREDICTABLE);
        }
        return found;
    }

    private static boolean containsContext(final String password, final Collection<String> context) {

        final String lowered = password.toLowerCase(Locale.ROOT);

        return context.stream()
            .filter(Objects::nonNull)
            .map(detail -> detail.toLowerCase(Locale.ROOT))
            .flatMap(detail -> Violation.pieces(detail).stream())
            .anyMatch(piece -> piece.length() >= CONTEXT_MIN_LENGTH && lowered.contains(piece));
    }

    /**
     * One rule a password can break, with the sentence that tells the person how.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Violation {

        /** Fewer than {@value PasswordPolicy#MIN_LENGTH} characters. */
        TOO_SHORT("The password must have at least " + MIN_LENGTH + CHARACTERS),

        /** More than {@value PasswordPolicy#MAX_LENGTH} characters. */
        TOO_LONG("The password must have at most " + MAX_LENGTH + CHARACTERS),

        /** Known to be a common or compromised password. */
        BLOCKED("This password is too common or has appeared in a data breach."),

        /** A run of one character, or one short unit repeated. */
        REPEATED("The password must not repeat the same characters."),

        /** A run of consecutive characters or a walk along a keyboard row. */
        PREDICTABLE("The password must not follow a sequence or a keyboard pattern."),

        /** Long enough but easy to guess: too little length or variety for its kind of characters. */
        TOO_GUESSABLE("The password is too easy to guess: make it longer or add a different kind of character."),

        /** Contains the account's own username or address. */
        CONTAINS_ACCOUNT_DETAIL("The password must not contain your username or your email address.");

        /** What the person is told. */
        private final String sentence;

        Violation(final String message) {

            this.sentence = message;
        }

        /**
         * What the person is told.
         *
         * @return the sentence.
         */
        public String message() {

            return sentence;
        }

        private static List<String> pieces(final String detail) {

            final int at = detail.indexOf('@');

            if (at > 0) {

                return List.of(detail, detail.substring(0, at));
            }
            return List.of(detail);
        }
    }
}
