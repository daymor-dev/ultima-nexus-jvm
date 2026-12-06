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
import org.springframework.jdbc.core.simple.JdbcClient;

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

    /** The text of the note the other account writes. */
    private static final String BREAD = "buy bread";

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

    /** The status of a note that is not the caller's, which reads as absent. */
    private static final int NOT_FOUND = 404;

    /** The status of a request that created something. */
    private static final int CREATED = 201;

    /** Counts the notes an owner holds. */
    private static final String COUNT = "SELECT count(*) FROM note WHERE \"owner\" = :owner";

    /** Reads the rows. */
    @Autowired
    private JdbcClient database;

    private static String body(final String text) {

        return "{\"text\":\"" + text + "\"}";
    }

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

        return database.sql(COUNT).param("owner", account).query(Long.class).single();
    }

    @Test
    void shouldKeepNotesWithTheAccountThatWroteThemAndHideThemFromOthers() {

        final AccountApi api = AccountApi.nativeClient(port());
        final String mine = signedUp("notes" + System.nanoTime());
        final String theirs = signedUp("other" + System.nanoTime());

        final AccountAnswer created = api.post(NOTES, mine, body(MILK));

        assertThat(created.status()).isIn(OK, CREATED);
        assertThat(api.post(NOTES, theirs, body(BREAD)).status()).isIn(OK, CREATED);
        assertThat(api.get(NOTES, mine).body()).contains(MILK).doesNotContain(BREAD);
        assertThat(api.get(NOTES, theirs).body()).contains(BREAD).doesNotContain(MILK);
    }

    // The entity declares no @Queryable: the list still reads through the owner predicate, and so does the lookup.
    @Test
    void shouldAnswerNotFoundForAnotherAccountsNoteById() {

        final AccountApi api = AccountApi.nativeClient(port());
        final String mine = signedUp("keeper" + System.nanoTime());
        final String theirs = signedUp("peeker" + System.nanoTime());
        final String id = api.post(NOTES, mine, body(MILK)).text(ID);

        assertThat(api.get(NOTES + "/" + id, mine).status()).isEqualTo(OK);
        assertThat(api.get(NOTES + "/" + id, theirs).status()).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldDeleteTheNotesOfAnAccountWhenTheAccountIsDeleted() {

        final AccountApi api = AccountApi.nativeClient(port());
        final String name = "gone" + System.nanoTime();
        final String access = signedUp(name);
        final String id = api.profile(access).text(ID);
        api.post(NOTES, access, body("first"));
        api.post(NOTES, access, body("second"));
        assertThat(notesOf(id)).isEqualTo(WRITTEN);

        final String fresh = api.reauthenticate(access, PASSWORD).text(ACCESS);

        assertThat(api.credentials().deleteAccount(fresh).status()).isEqualTo(NO_CONTENT);

        assertThat(notesOf(id)).isZero();
    }
}
