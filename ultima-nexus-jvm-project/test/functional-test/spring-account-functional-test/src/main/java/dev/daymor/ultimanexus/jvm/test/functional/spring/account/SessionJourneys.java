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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Registration, confirmation, sign-in and the life of a session: rotation of the refresh token with reuse detection, a
 * single winner under concurrency, and the ways a session ends.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SessionJourneys extends AccountJourneyContext {

    @Test
    default void shouldRegisterConfirmSignInAndReadTheProfile() {

        final String name = uniqueName();
        final AccountApi api = AccountApi.nativeClient(port());

        assertThat(activate(name).status()).isEqualTo(NO_CONTENT);
        final AccountAnswer pair = api.signIn(name, PASSWORD);

        assertThat(pair.status()).isEqualTo(OK);
        assertThat(pair.text("$.tokenType")).isEqualTo("Bearer");
        final AccountAnswer profile = api.profile(pair.text(ACCESS));
        assertThat(profile.status()).isEqualTo(OK);
        assertThat(profile.text("$.username")).isEqualTo(name);
        assertThat(profile.text("$.email")).isEqualTo(addressOf(name));
        assertThat(profile.body()).doesNotContain("password_hash", "passwordHash");
    }

    @Test
    default void shouldRefuseSignInUntilTheAddressIsConfirmed() {

        final String name = uniqueName();
        final AccountApi api = AccountApi.nativeClient(port());

        api.register(name, addressOf(name), PASSWORD);

        assertThat(api.signIn(name, PASSWORD).status()).isEqualTo(UNAUTHORIZED);
        api.verifyEmail(mails().awaitCode(addressOf(name), subjects().confirm()));
        assertThat(api.signIn(name, PASSWORD).status()).isEqualTo(OK);
    }

    @Test
    default void shouldRefuseProtectedRoutesWithoutAnAccessToken() {

        final AccountApi api = AccountApi.nativeClient(port());

        assertThat(api.profile("not-a-token").status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.get(AccountApi.DEFAULT_MOUNT + "/account", null).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.post(AccountApi.DEFAULT_MOUNT + "/sign-out-all", null, "{}").status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.post(AccountApi.DEFAULT_MOUNT + "/password/change/code", null, "{}").status())
            .isEqualTo(UNAUTHORIZED);
    }

    @Test
    default void shouldRotateTheRefreshTokenAndRevokeTheFamilyWhenSpentTokenIsReplayed() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final AccountAnswer first = api.signIn(name, PASSWORD);

        final AccountAnswer second = api.refresh(first.text(REFRESH));

        assertThat(second.status()).isEqualTo(OK);
        assertThat(second.text(REFRESH)).isNotEqualTo(first.text(REFRESH));
        assertThat(api.refresh(first.text(REFRESH)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.refresh(second.text(REFRESH)).status()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    default void shouldLetExactlyOneOfManyConcurrentRefreshesWin() throws InterruptedException, ExecutionException {

        final String name = uniqueName();
        activate(name);
        final String refreshToken = AccountApi.nativeClient(port()).signIn(name, PASSWORD).text(REFRESH);
        final List<Callable<Integer>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> AccountApi.nativeClient(port()).refresh(refreshToken).status());
        }
        int winners = 0;

        try (ExecutorService pool = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<Integer> result: pool.invokeAll(racers, RACE_LIMIT.toSeconds(), TimeUnit.SECONDS)) {

                if (result.get() == OK) {

                    winners++;
                }
            }
        }
        assertThat(winners).isEqualTo(1);
    }

    @Test
    default void shouldEndEverySessionAtOnceWhenSigningOutEverywhere() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final AccountAnswer phone = api.signIn(name, PASSWORD);
        final AccountAnswer laptop = api.signIn(name, PASSWORD);

        assertThat(api.signOutAll(phone.text(ACCESS)).status()).isEqualTo(NO_CONTENT);

        assertThat(api.profile(phone.text(ACCESS)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.profile(laptop.text(ACCESS)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.refresh(laptop.text(REFRESH)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.signIn(name, PASSWORD).status()).isEqualTo(OK);
    }

    @Test
    default void shouldEndOnlyTheSessionSignedOut() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final AccountAnswer phone = api.signIn(name, PASSWORD);
        final AccountAnswer laptop = api.signIn(name, PASSWORD);

        assertThat(api.signOut(phone.text(REFRESH)).status()).isEqualTo(NO_CONTENT);

        assertThat(api.refresh(phone.text(REFRESH)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.refresh(laptop.text(REFRESH)).status()).isEqualTo(OK);
        assertThat(api.signOut("a-token-nobody-issued").status()).isEqualTo(NO_CONTENT);
    }
}
