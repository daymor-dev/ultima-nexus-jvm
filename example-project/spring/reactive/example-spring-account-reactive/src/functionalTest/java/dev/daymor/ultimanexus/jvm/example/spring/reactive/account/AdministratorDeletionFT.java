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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.account;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountAnswer;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountApi;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The last administrator cannot delete their account and stays signed in; two administrators who delete at the same
 * moment leave exactly one, because deletions are serialized and the guard sees the one before it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AdministratorDeletionFT extends AccountFixture {

    /** A password that meets the policy. */
    private static final String PASSWORD = "correct horse battery staple 42";

    /** The bootstrap administrator the fixture configures. */
    private static final String BOOTSTRAP = "admin";

    /** The JSON path of the access token. */
    private static final String ACCESS = "$.accessToken";

    /** The JSON path of the account identifier. */
    private static final String ID = "$.id";

    /** The JSON path of the problem's code. */
    private static final String TITLE = "$.title";

    /** The status of a deletion that went through. */
    private static final int NO_CONTENT = 204;

    /** The status of a deletion the application refused. */
    private static final int CONFLICT = 409;

    /** The status of a request served. */
    private static final int OK = 200;

    /** The status of a sign-in that is refused. */
    private static final int UNAUTHORIZED = 401;

    /** Grants the administrator role. */
    private static final String GRANT = "INSERT INTO local_account_role (account_id, role) VALUES (:id, 'ADMIN')";

    /** Sets the status of the bootstrap administrator. */
    private static final String SET_STATUS = "UPDATE local_account SET status = :status WHERE username = :username";

    /** Reads and writes the rows. */
    @Autowired
    private DatabaseClient database;

    private static String addressOf(final String name) {

        return name + "@example.org";
    }

    private String signedUp(final String name) {

        final AccountApi api = AccountApi.nativeClient(port());

        api.register(name, addressOf(name), PASSWORD);
        api.verifyEmail(mails().awaitCode(addressOf(name), "Confirm your email address"));
        return api.signIn(name, PASSWORD).text(ACCESS);
    }

    private void grantAdministrator(final String id) {

        database.sql(GRANT).bind("id", UUID.fromString(id)).fetch().rowsUpdated().block();
    }

    private void setBootstrapStatus(final String status) {

        database.sql(SET_STATUS).bind("status", status).bind("username", BOOTSTRAP).fetch().rowsUpdated().block();
    }

    private static Callable<Integer> deletion(final AccountApi api, final String access) {

        return () -> api.credentials().deleteAccount(access).status();
    }

    @Test
    void shouldRefuseTheLastAdministratorAndKeepThemSignedIn() {

        final AccountApi api = AccountApi.nativeClient(port());
        final String fresh = api.reauthenticate(api.signIn(BOOTSTRAP, PASSWORD).text(ACCESS), PASSWORD).text(ACCESS);

        final AccountAnswer refused = api.credentials().deleteAccount(fresh);

        assertThat(refused.status()).isEqualTo(CONFLICT);
        assertThat(refused.text(TITLE)).isEqualTo("last_administrator");
        assertThat(api.profile(fresh).status()).as("the refusal did not end the session").isEqualTo(OK);
        assertThat(api.signIn(BOOTSTRAP, PASSWORD).status()).as("the account is untouched").isEqualTo(OK);
    }

    @Test
    void shouldLetExactlyOneOfTwoSimultaneousDeletionsOfTheLastTwoAdministratorsSucceed()
        throws InterruptedException, ExecutionException {

        final AccountApi api = AccountApi.nativeClient(port());
        final String firstName = "chief" + System.nanoTime();
        final String secondName = "deputy" + System.nanoTime();
        final String first = signedUp(firstName);
        final String second = signedUp(secondName);
        grantAdministrator(api.profile(first).text(ID));
        grantAdministrator(api.profile(second).text(ID));
        setBootstrapStatus("DISABLED");

        try {

            final String firstFresh = api.reauthenticate(first, PASSWORD).text(ACCESS);
            final String secondFresh = api.reauthenticate(second, PASSWORD).text(ACCESS);
            final List<Integer> statuses = new ArrayList<>();

            try (ExecutorService executor = Executors.newFixedThreadPool(2)) {

                for (final Future<Integer> status: executor
                    .invokeAll(List.of(deletion(api, firstFresh), deletion(api, secondFresh)))) {

                    statuses.add(status.get());
                }
            }

            assertThat(statuses).containsExactlyInAnyOrder(NO_CONTENT, CONFLICT);
            assertThat(List.of(api.signIn(firstName, PASSWORD).status(), api.signIn(secondName, PASSWORD).status()))
                .as("exactly one administrator can still sign in")
                .containsExactlyInAnyOrder(OK, UNAUTHORIZED);
        } finally {

            setBootstrapStatus("ACTIVE");
        }
    }
}
