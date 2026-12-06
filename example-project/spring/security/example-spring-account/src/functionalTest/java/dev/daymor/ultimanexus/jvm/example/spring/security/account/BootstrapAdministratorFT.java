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

package dev.daymor.ultimanexus.jvm.example.spring.security.account;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.daymor.ultimanexus.jvm.configuration.spring.account.AccountBootstrapOutcome;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountAnswer;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountApi;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The first administrator is created from configuration while there are no accounts, is active at once and signs in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BootstrapAdministratorFT extends AccountFixture {

    /** The administrator's username. */
    private static final String ADMIN = "admin";

    /** The administrator's password, as the fixture configures it. */
    private static final String PASSWORD = "correct horse battery staple 42";

    /** The JSON path of the access token. */
    private static final String ACCESS = "$.accessToken";

    /** The status of a request served. */
    private static final int OK = 200;

    /** What the start-up did. */
    @Autowired
    private AccountBootstrapOutcome outcome;

    @Test
    void shouldSignInTheAdministratorTheStartUpCreated() {

        final AccountAnswer pair = AccountApi.nativeClient(port()).signIn(ADMIN, PASSWORD);

        assertThat(outcome.created()).isTrue();
        assertThat(pair.status()).isEqualTo(OK);
        assertThat(AccountApi.nativeClient(port()).profile(pair.text(ACCESS)).body()).contains("ADMIN");
    }

    @Test
    void shouldNeverLogOrReturnTheAdministratorsPassword() {

        final AccountAnswer pair = AccountApi.nativeClient(port()).signIn(ADMIN, PASSWORD);

        assertThat(AccountApi.nativeClient(port()).profile(pair.text(ACCESS)).body()).doesNotContain("correct horse");
    }
}
