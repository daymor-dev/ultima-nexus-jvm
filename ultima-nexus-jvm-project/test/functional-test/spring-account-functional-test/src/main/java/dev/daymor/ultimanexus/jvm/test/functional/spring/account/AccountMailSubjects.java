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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;

/**
 * The subjects the journeys wait for: one for each mail they read, as the application's composer words it.
 *
 * <p>
 * The journeys find a mail by the start of its subject. An application that words its own mails builds the subjects
 * from its composer with {@link #of(AccountMailComposer)}, so the journeys follow the wording instead of repeating
 * it. That works for a composer whose subjects do not depend on the recipient; the mail a subject is read from is
 * composed for a fixed example recipient.
 * </p>
 *
 * {@snippet :
 *
 * AccountMailSubjects subjects = AccountMailSubjects.of(composer);
 * }
 *
 * @param  bySubject the subject of each mail type the journeys read.
 * @author           Malcolm Rozé
 * @see              AccountJourneyContext#subjects()
 * @since            0.9.0
 */
public record AccountMailSubjects(Map<AccountMailType, String> bySubject) {

    /** The mails the journeys read. */
    private static final List<AccountMailType> READ = List.of(AccountMailType.VERIFY_EMAIL,
        AccountMailType.RESET_PASSWORD, AccountMailType.CHANGE_PASSWORD, AccountMailType.CONFIRM_NEW_EMAIL,
        AccountMailType.EMAIL_WAS_CHANGED, AccountMailType.ADDRESS_ALREADY_REGISTERED,
        AccountMailType.EMAIL_CHANGE_REQUESTED, AccountMailType.PROVIDER_LINKED);

    /** The recipient of the mail a subject is read from. */
    private static final String EXAMPLE_ADDRESS = "journeys@example.org";

    /** The username of the example recipient. */
    private static final String EXAMPLE_NAME = "journeys";

    /** A code of the shape the service issues. */
    private static final String EXAMPLE_CODE = "ab".repeat(32);

    /** How long the example code works. */
    private static final Duration EXAMPLE_VALIDITY = Duration.ofMinutes(30);

    /**
     * Canonical constructor: keeps a copy and enforces that every mail the journeys read has a subject.
     *
     * @param bySubject the subject of each mail type the journeys read.
     */
    public AccountMailSubjects {

        final Map<AccountMailType, String> copy = new EnumMap<>(AccountMailType.class);
        copy.putAll(Objects.requireNonNull(bySubject, "bySubject"));

        for (final AccountMailType type: READ) {

            Objects.requireNonNull(copy.get(type), type::name);
        }
        bySubject = Map.copyOf(copy);
    }

    /**
     * The subjects of the module's English composer.
     *
     * {@snippet :
     *
     * AccountMailSubjects subjects = AccountMailSubjects.english();
     * }
     *
     * @return the subjects the journeys wait for when the application keeps the default composer.
     */
    public static AccountMailSubjects english() {

        return new AccountMailSubjects(Map.of(AccountMailType.VERIFY_EMAIL, "Confirm your email address",
            AccountMailType.RESET_PASSWORD, "Reset your password", AccountMailType.CHANGE_PASSWORD,
            "Confirm your password change", AccountMailType.CONFIRM_NEW_EMAIL, "Confirm your new email address",
            AccountMailType.EMAIL_WAS_CHANGED, "The email address of your account was changed",
            AccountMailType.ADDRESS_ALREADY_REGISTERED, "Your email address is already registered",
            AccountMailType.EMAIL_CHANGE_REQUESTED, "A change of your email address was requested",
            AccountMailType.PROVIDER_LINKED, "A sign-in provider was linked to your account"));
    }

    /**
     * The subjects of a composer, read from the mails it words.
     *
     * {@snippet :
     *
     * AccountMailSubjects subjects = AccountMailSubjects.of(applicationComposer);
     * }
     *
     * @param  composer the composer the application under test uses.
     * @return          the subjects, one for each mail the journeys read.
     */
    public static AccountMailSubjects of(final AccountMailComposer composer) {

        Objects.requireNonNull(composer, "composer");
        final Map<AccountMailType, String> read = new EnumMap<>(AccountMailType.class);

        for (final AccountMailType type: READ) {

            read.put(type, subject(composer, type));
        }
        return new AccountMailSubjects(read);
    }

    /**
     * The subject of the mail that confirms an address.
     *
     * @return the subject.
     */
    public String confirm() {

        return bySubject.get(AccountMailType.VERIFY_EMAIL);
    }

    /**
     * The subject of the mail that carries a reset code.
     *
     * @return the subject.
     */
    public String reset() {

        return bySubject.get(AccountMailType.RESET_PASSWORD);
    }

    /**
     * The subject of the mail that carries a password change code.
     *
     * @return the subject.
     */
    public String change() {

        return bySubject.get(AccountMailType.CHANGE_PASSWORD);
    }

    /**
     * The subject of the mail to the new address.
     *
     * @return the subject.
     */
    public String newAddress() {

        return bySubject.get(AccountMailType.CONFIRM_NEW_EMAIL);
    }

    /**
     * The subject of the notice to the old address that carries the report code.
     *
     * @return the subject.
     */
    public String report() {

        return bySubject.get(AccountMailType.EMAIL_WAS_CHANGED);
    }

    /**
     * The subject of the mail to an address that is already registered.
     *
     * @return the subject.
     */
    public String taken() {

        return bySubject.get(AccountMailType.ADDRESS_ALREADY_REGISTERED);
    }

    /**
     * The subject of the notice to the current address that a change of address was requested.
     *
     * @return the subject.
     */
    public String requested() {

        return bySubject.get(AccountMailType.EMAIL_CHANGE_REQUESTED);
    }

    /**
     * The subject of the notice that a sign-in provider was linked to the account.
     *
     * @return the subject.
     */
    public String linked() {

        return bySubject.get(AccountMailType.PROVIDER_LINKED);
    }

    private static String subject(final AccountMailComposer composer, final AccountMailType type) {

        String code = null;
        Duration validFor = null;

        if (type.carriesCode()) {

            code = EXAMPLE_CODE;
            validFor = EXAMPLE_VALIDITY;
        }
        return composer.compose(new AccountMail(type, EXAMPLE_ADDRESS, EXAMPLE_NAME, code, validFor, Locale.ENGLISH))
            .subject();
    }
}
