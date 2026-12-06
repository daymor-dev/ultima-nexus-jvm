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
import java.util.Locale;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.account.ComposedMail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The default mail wording: the code in the body, a notice without one, nothing the recipient did not give. */
class EnglishAccountMailComposerTest {

    /** The recipient of the mails. */
    private static final String MAIL_ADDRESS = "m@example.org";

    /** The username in the mails. */
    private static final String NAME = "malcolm";

    /** The hours of a day. */
    private static final long DAY_HOURS = 24;

    /** The minutes of half an hour. */
    private static final long HALF_HOUR = 30;

    /** Seconds that round up to a minute. */
    private static final long TEN_SECONDS = 10;

    /** A code as the service issues it. */
    private static final String CODE = "ab".repeat(32);

    /** The composer under test. */
    private final EnglishAccountMailComposer composer = new EnglishAccountMailComposer();

    private ComposedMail compose(final AccountMailType type, final Duration validFor) {

        String code = null;

        if (type.carriesCode()) {

            code = CODE;
        }
        return composer.compose(new AccountMail(type, MAIL_ADDRESS, NAME, code, validFor, Locale.ENGLISH));
    }

    @Test
    void shouldPutTheCodeInTheBodyOfEveryMailThatCarriesOneAndInNoOther() {

        for (final AccountMailType type: AccountMailType.values()) {

            final ComposedMail mail = compose(type, Duration.ofMinutes(HALF_HOUR));

            assertThat(mail.subject()).isNotBlank().doesNotContain("\n");
            assertThat(mail.textBody().contains(CODE)).as(type.name()).isEqualTo(type.carriesCode());
            assertThat(mail.textBody()).contains(NAME);
        }
    }

    @Test
    void shouldSayHowLongTheCodeWorksInHoursOrMinutes() {

        assertThat(compose(AccountMailType.VERIFY_EMAIL, Duration.ofHours(DAY_HOURS)).textBody())
            .contains("The code works for 24 hours.");
        assertThat(compose(AccountMailType.RESET_PASSWORD, Duration.ofMinutes(HALF_HOUR)).textBody())
            .contains("The code works for 30 minutes.");
        assertThat(compose(AccountMailType.CONFIRM_NEW_EMAIL, Duration.ofHours(1)).textBody())
            .contains("The code works for 1 hour.");
        assertThat(compose(AccountMailType.CHANGE_PASSWORD, Duration.ofSeconds(TEN_SECONDS)).textBody())
            .contains("The code works for 1 minute.");
    }

    @Test
    void shouldWordTheLinkNoticeAndTheChangeRequestNoticeAsTheirOwnMails() {

        final ComposedMail linked = compose(AccountMailType.PROVIDER_LINKED, null);
        final ComposedMail requested = compose(AccountMailType.EMAIL_CHANGE_REQUESTED, null);

        assertThat(linked.subject()).isEqualTo("A sign-in provider was linked to your account");
        assertThat(requested.subject()).isEqualTo("A change of your email address was requested");
        assertThat(linked.subject()).isNotEqualTo(compose(AccountMailType.PASSWORD_WAS_CHANGED, null).subject());
        assertThat(requested.subject()).isNotEqualTo(compose(AccountMailType.PASSWORD_WAS_CHANGED, null).subject());
        assertThat(linked.textBody()).contains("linked").contains("If this was not you");
        assertThat(requested.textBody()).contains("requested").contains("keeps this address");
    }

    @Test
    void shouldNotLetUsernameBreakTheLinesOfTheMail() {

        final ComposedMail mail = composer.compose(new AccountMail(AccountMailType.ADDRESS_ALREADY_REGISTERED,
            MAIL_ADDRESS, "mal\r\nBcc: x@example.org", null, null, Locale.ENGLISH));

        assertThat(mail.textBody()).startsWith("Hello mal  Bcc: x@example.org,");
        assertThat(mail.subject()).doesNotContain("Bcc");
    }

    @Test
    void shouldNotShowTheCodeInTheTextOfTheMailRecord() {

        final AccountMail mail = new AccountMail(AccountMailType.RESET_PASSWORD, MAIL_ADDRESS, NAME, CODE,
            Duration.ofMinutes(HALF_HOUR), Locale.ENGLISH);

        assertThat(mail.toString()).doesNotContain(CODE).doesNotContain(MAIL_ADDRESS);
    }

    @Test
    void shouldRefuseSubjectOfMoreThanOneLine() {

        assertThatThrownBy(() -> new ComposedMail("first\nsecond", "body"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
