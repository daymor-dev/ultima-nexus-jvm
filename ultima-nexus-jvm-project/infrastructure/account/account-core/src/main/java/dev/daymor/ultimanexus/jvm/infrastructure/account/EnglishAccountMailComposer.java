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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.ComposedMail;

/**
 * The default {@link AccountMailComposer}: plain English text with the code in the body.
 *
 * <p>
 * The code is something to paste, not a link: a native client has no page to open. An application that wants other
 * wording, a link or another language registers its own composer.
 * </p>
 *
 * {@snippet :
 *
 * ComposedMail mail = new EnglishAccountMailComposer().compose(accountMail);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EnglishAccountMailComposer implements AccountMailComposer {

    /** The line that follows a code the recipient did not ask for. */
    private static final String IGNORE = "If you did not ask for this, you can ignore this message.";

    /** The line that follows a notice the recipient may not have caused. */
    private static final String NOT_YOU = "If this was not you, reset your password now.";

    /** Minutes in an hour. */
    private static final long MINUTES_PER_HOUR = 60;

    /** The subject of the notice of a changed password. */
    private static final String PASSWORD_CHANGED_SUBJECT = "Your password was changed";

    /** The break between paragraphs. */
    private static final String PARAGRAPH = "\n\n";

    /** The start of the sentence that says how long a code works. */
    private static final String WORKS_FOR = "The code works for ";

    /** One, the count that takes no plural. */
    private static final long SINGULAR = 1;

    /** The sentence that introduces a code. */
    private static final String CODE_INTRO = "Your code is:";

    /** {@inheritDoc} */
    @Override
    public ComposedMail compose(final AccountMail mail) {

        Objects.requireNonNull(mail, "mail");
        final String greeting = greeting(mail.username());

        if (mail.type().carriesCode()) {

            return codeMail(mail, greeting);
        }
        return notice(mail, greeting);
    }

    private static ComposedMail codeMail(final AccountMail mail, final String greeting) {

        return switch (mail.type()) {

            case VERIFY_EMAIL -> withCode("Confirm your email address", greeting,
                "Thank you for registering. Enter this code to confirm your email address.", mail, IGNORE);
            case RESET_PASSWORD
                -> withCode("Reset your password", greeting, "Enter this code to choose a new password.", mail, IGNORE);
            case CHANGE_PASSWORD -> withCode("Confirm your password change", greeting,
                "Enter this code to confirm that you want to change your password.", mail, IGNORE);
            case CONFIRM_NEW_EMAIL -> withCode("Confirm your new email address", greeting,
                "Enter this code to make this address the email address of your account.", mail, IGNORE);
            default -> withCode("The email address of your account was changed", greeting,
                "The email address of your account was changed to another address. If you did this, no action is "
                    + "needed. If you did not, enter this code to revert the change and sign out every device, "
                    + "then reset your password.",
                mail, "");
        };
    }

    private static ComposedMail notice(final AccountMail mail, final String greeting) {

        return switch (mail.type()) {

            case ADDRESS_ALREADY_REGISTERED -> new ComposedMail("Your email address is already registered",
                greeting
                    + "Someone tried to register an account with this email address, which already has one. "
                    + "If it was you, sign in or choose \"forgot password\". "
                    + IGNORE);
            case USERNAME_UNAVAILABLE -> new ComposedMail("That username is not available",
                greeting
                    + "The account could not be created because the username you chose is not available. "
                    + "Please register again with another username. "
                    + IGNORE);
            case PASSWORD_WAS_RESET -> new ComposedMail(PASSWORD_CHANGED_SUBJECT,
                greeting
                    + "The password of your account was changed with a reset code. All devices were signed out. "
                    + NOT_YOU);
            case PROVIDER_LINKED -> new ComposedMail("A sign-in provider was linked to your account",
                greeting
                    + "A sign-in provider that confirmed this email address was linked to your account, so it can be "
                    + "used to sign in. "
                    + NOT_YOU);
            case EMAIL_CHANGE_REQUESTED -> new ComposedMail("A change of your email address was requested",
                greeting
                    + "A change of the email address of your account was requested. The change takes effect only "
                    + "when a code sent to the new address is entered; until then your account keeps this address. "
                    + NOT_YOU);
            default -> new ComposedMail(PASSWORD_CHANGED_SUBJECT,
                greeting + "The password of your account was changed. Your other devices were signed out. " + NOT_YOU);
        };
    }

    private static ComposedMail withCode(
        final String subject, final String greeting, final String sentence, final AccountMail mail,
        final String closing) {

        final String code = Objects.toString(mail.code(), "");
        final StringBuilder body = new StringBuilder(greeting).append(sentence)
            .append(PARAGRAPH)
            .append(CODE_INTRO)
            .append(PARAGRAPH)
            .append(code)
            .append(PARAGRAPH)
            .append(validity(mail.validFor()));

        if (!closing.isEmpty()) {

            body.append(' ').append(closing);
        }
        return new ComposedMail(subject, body.append('\n').toString());
    }

    private static String greeting(final @Nullable String username) {

        if (username == null) {

            return "Hello," + PARAGRAPH;
        }
        return "Hello " + username.replaceAll("\\p{Cntrl}", " ") + "," + PARAGRAPH;
    }

    private static String validity(final @Nullable Duration validFor) {

        if (validFor == null) {

            return "";
        }
        final long minutes = Math.max(1, validFor.toMinutes());

        if (minutes % MINUTES_PER_HOUR == 0) {

            final long hours = minutes / MINUTES_PER_HOUR;

            return WORKS_FOR + hours + plural(" hour", hours) + ".";
        }
        return WORKS_FOR + minutes + plural(" minute", minutes) + ".";
    }

    private static String plural(final String unit, final long count) {

        if (count == SINGULAR) {

            return unit;
        }
        return unit + "s";
    }
}
