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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the routes must not reveal: answers that look the same whether or not an address or an account exists, and
 * refusals that say why a password was refused without echoing it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface PrivacyJourneys extends AccountJourneyContext {

    @Test
    default void shouldAnswerRegistrationTheSameWhetherOrNotTheAddressIsTaken() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String fresh = uniqueName();

        final AccountAnswer forNewcomer = api.register(fresh, addressOf(fresh), PASSWORD);
        final AccountAnswer forTakenAddress = api.register(uniqueName(), addressOf(name), PASSWORD);

        assertThat(forNewcomer.status()).isEqualTo(ACCEPTED);
        assertThat(forTakenAddress.observable()).isEqualTo(forNewcomer.observable());
        assertThat(mails().await(addressOf(name), subjects().taken()).textBody()).doesNotContain(PASSWORD);
    }

    @Test
    default void shouldAnswerForgottenPasswordTheSameWhetherOrNotTheAddressIsKnown() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String stranger = addressOf(uniqueName());

        final AccountAnswer known = api.credentials().forgotPassword(addressOf(name));
        final AccountAnswer unknown = api.credentials().forgotPassword(stranger);

        assertThat(known.status()).isEqualTo(ACCEPTED);
        assertThat(unknown.observable()).isEqualTo(known.observable());
        mails().awaitCode(addressOf(name), subjects().reset());
        assertThat(mails().count(stranger)).isZero();
    }

    @Test
    default void shouldAnswerEverySignInRefusalWithTheSameBytes() {

        final String confirmed = uniqueName();
        final String pending = uniqueName();
        activate(confirmed);
        final AccountApi api = AccountApi.nativeClient(port());
        api.register(pending, addressOf(pending), PASSWORD);

        final AccountAnswer unknown = api.signIn(uniqueName(), PASSWORD);
        final AccountAnswer wrong = api.signIn(confirmed, NEWER_PASSWORD);
        final AccountAnswer unconfirmed = api.signIn(pending, PASSWORD);

        assertThat(unknown.status()).isEqualTo(UNAUTHORIZED);
        assertThat(wrong.observable()).isEqualTo(unknown.observable());
        assertThat(unconfirmed.observable()).isEqualTo(unknown.observable());
    }

    @Test
    default void shouldRefusePasswordThePolicyRefusesAndSayWhy() {

        final String name = uniqueName();
        final AccountAnswer refused = AccountApi.nativeClient(port()).register(name, addressOf(name), "short");

        assertThat(refused.status()).isEqualTo(BAD_REQUEST);
        assertThat(refused.text("$.title")).isEqualTo("invalid_account_request");
        assertThat(refused.has("$.reasons[0]")).isTrue();
        assertThat(refused.body()).doesNotContain("short\"");
    }

    @Test
    default void shouldRefusePasswordTooLongToBeHashed() {

        final AccountAnswer refused = AccountApi.nativeClient(port()).signIn(uniqueName(), "x".repeat(5000));

        assertThat(refused.status()).isEqualTo(BAD_REQUEST);
    }
}
