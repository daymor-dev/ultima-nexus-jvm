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

import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountAnswer;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountApi;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What an account owns follows the account: its notes are its own, stay with it when the username changes, and are
 * deleted with it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnedNotesFT extends AccountFixture {

    /** A password that meets the policy. */
    private static final String PASSWORD = "correct horse battery staple 42";

    /** The text of the note the sharing test writes. */
    private static final String MILK = "buy milk";

    /** The notes collection. */
    private static final String NOTES = "/api/notes";

    /** The JSON path of the access token. */
    private static final String ACCESS = "$.accessToken";

    /** The JSON path of the identifier. */
    private static final String ID = "$.id";

    /** The notes the deletion test writes. */
    private static final long WRITTEN = 2;

    /** The status of an account deleted. */
    private static final int NO_CONTENT = 204;

    /** The status of a request served. */
    private static final int OK = 200;

    /** The status of a request that created something. */
    private static final int CREATED = 201;

    /** Counts the notes an owner holds. */
    private static final String COUNT = "SELECT count(*) AS n FROM note WHERE \"owner\" = :owner";

    /** Reads the rows. */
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

    private long notesOf(final String account) {

        final Long count
            = database.sql(COUNT).bind("owner", account).map(row -> row.get("n", Long.class)).one().block();

        return Objects.requireNonNullElse(count, 0L);
    }

    @Test
    void shouldKeepNotesWithTheAccountThatWroteThemAndHideThemFromOthers() {

        final AccountApi api = AccountApi.nativeClient(port());
        final String mine = signedUp("notes" + System.nanoTime());
        final String theirs = signedUp("other" + System.nanoTime());

        final AccountAnswer created = api.post(NOTES, mine, "{\"text\":\"" + MILK + "\"}");

        assertThat(created.status()).isIn(OK, CREATED);
        assertThat(api.get(NOTES, mine).body()).contains(MILK);
        assertThat(api.get(NOTES, theirs).body()).doesNotContain(MILK);
    }

    @Test
    void shouldDeleteTheNotesOfAnAccountWhenTheAccountIsDeleted() {

        final AccountApi api = AccountApi.nativeClient(port());
        final String name = "gone" + System.nanoTime();
        final String access = signedUp(name);
        final String id = api.profile(access).text(ID);
        api.post(NOTES, access, "{\"text\":\"first\"}");
        api.post(NOTES, access, "{\"text\":\"second\"}");
        assertThat(notesOf(id)).isEqualTo(WRITTEN);

        final String fresh = api.reauthenticate(access, PASSWORD).text(ACCESS);

        assertThat(api.credentials().deleteAccount(fresh).status()).isEqualTo(NO_CONTENT);

        assertThat(notesOf(id)).isZero();
    }
}
