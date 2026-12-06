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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.account.ComposedMail;
import dev.daymor.ultimanexus.jvm.infrastructure.account.EnglishAccountMailComposer;

import static org.assertj.core.api.Assertions.assertThat;

/** The subjects the journeys wait for follow the composer they are given, and the default follows the module's. */
class AccountMailSubjectsTest {

    /** The body of every mail of the test composer. */
    private static final String BODY = "body";

    /** The subject of the confirmation mail of the test composer. */
    private static final String ITS_OWN_CONFIRM = "Welcome aboard";

    private static ComposedMail itsOwnWording(final AccountMail mail) {

        if (mail.type() == AccountMailType.VERIFY_EMAIL) {

            return new ComposedMail(ITS_OWN_CONFIRM, BODY);
        }
        return new ComposedMail(mail.type().name(), BODY);
    }

    @Test
    void shouldReadEverySubjectFromTheComposerOfTheApplication() {

        final AccountMailSubjects subjects = AccountMailSubjects.of(AccountMailSubjectsTest::itsOwnWording);

        assertThat(subjects.confirm()).isEqualTo(ITS_OWN_CONFIRM);
        assertThat(subjects.reset()).isEqualTo("RESET_PASSWORD");
        assertThat(subjects.change()).isEqualTo("CHANGE_PASSWORD");
        assertThat(subjects.newAddress()).isEqualTo("CONFIRM_NEW_EMAIL");
        assertThat(subjects.report()).isEqualTo("EMAIL_WAS_CHANGED");
        assertThat(subjects.taken()).isEqualTo("ADDRESS_ALREADY_REGISTERED");
        assertThat(subjects.requested()).isEqualTo("EMAIL_CHANGE_REQUESTED");
        assertThat(subjects.linked()).isEqualTo("PROVIDER_LINKED");
    }

    @Test
    void shouldKeepTheEnglishDefaultsEqualToTheSubjectsOfTheModulesComposer() {

        assertThat(AccountMailSubjects.of(new EnglishAccountMailComposer())).isEqualTo(AccountMailSubjects.english());
    }
}
