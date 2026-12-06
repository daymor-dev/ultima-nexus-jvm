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
 * Changing credentials: reset and change of the password, a change of address with the report link, a change of
 * username, and the step-up before a deletion.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface CredentialJourneys extends AccountJourneyContext {

    @Test
    default void shouldResetThePasswordWithoutSigningInAndEndEverySession() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final AccountAnswer before = api.signIn(name, PASSWORD);

        assertThat(api.credentials().forgotPassword(addressOf(name)).status()).isEqualTo(ACCEPTED);
        final AccountAnswer reset
            = api.credentials().resetPassword(mails().awaitCode(addressOf(name), subjects().reset()), NEWER_PASSWORD);

        assertThat(reset.status()).isEqualTo(NO_CONTENT);
        assertThat(reset.body()).isEmpty();
        assertThat(api.profile(before.text(ACCESS)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.refresh(before.text(REFRESH)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.signIn(name, PASSWORD).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.signIn(name, NEWER_PASSWORD).status()).isEqualTo(OK);
    }

    @Test
    default void shouldRefuseSecondRedemptionOfTheSameResetCode() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());

        api.credentials().forgotPassword(addressOf(name));
        final String code = mails().awaitCode(addressOf(name), subjects().reset());

        assertThat(api.credentials().resetPassword(code, NEWER_PASSWORD).status()).isEqualTo(NO_CONTENT);
        assertThat(api.credentials().resetPassword(code, PASSWORD).status()).isEqualTo(BAD_REQUEST);
    }

    @Test
    default void shouldChangeThePasswordAndKeepOnlyTheRequestingDeviceSignedIn() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final AccountAnswer phone = api.signIn(name, PASSWORD);
        final AccountAnswer laptop = api.signIn(name, PASSWORD);

        assertThat(api.credentials().requestPasswordChangeCode(phone.text(ACCESS)).status()).isEqualTo(ACCEPTED);
        final AccountAnswer changed = api.credentials()
            .changePassword(phone.text(ACCESS), new AccountCredentialsApi.PasswordChange(PASSWORD,
                mails().awaitCode(addressOf(name), subjects().change()), NEWER_PASSWORD));

        assertThat(changed.status()).isEqualTo(OK);
        assertThat(api.profile(changed.text(ACCESS)).status()).isEqualTo(OK);
        assertThat(api.profile(laptop.text(ACCESS)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.refresh(laptop.text(REFRESH)).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.refresh(changed.text(REFRESH)).status()).isEqualTo(OK);
        assertThat(api.signIn(name, NEWER_PASSWORD).status()).isEqualTo(OK);
    }

    @Test
    default void shouldChangeTheAddressAndRevertItWhenTheOldAddressReportsIt() {

        final String name = uniqueName();
        final String moved = addressOf(name + "moved");
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String access = api.signIn(name, PASSWORD).text(ACCESS);

        assertThat(api.credentials().requestEmailChange(access, moved, PASSWORD).status()).isEqualTo(ACCEPTED);
        assertThat(mails().await(addressOf(name), subjects().requested()).textBody()).doesNotContain(moved);
        assertThat(
            api.credentials().confirmEmailChange(access, mails().awaitCode(moved, subjects().newAddress())).status())
            .isEqualTo(NO_CONTENT);
        assertThat(api.profile(access).text(EMAIL_PATH)).isEqualTo(moved);

        final String report = mails().awaitCode(addressOf(name), subjects().report());
        assertThat(api.credentials().reportEmailChange(report).status()).isEqualTo(NO_CONTENT);

        assertThat(api.profile(access).status()).isEqualTo(UNAUTHORIZED);
        final String again = api.signIn(name, PASSWORD).text(ACCESS);
        assertThat(api.profile(again).text(EMAIL_PATH)).isEqualTo(addressOf(name));
        assertThat(api.credentials().reportEmailChange(report).status()).isEqualTo(BAD_REQUEST);
    }

    @Test
    default void shouldKeepTheSameAccountWhenTheUsernameChanges() {

        final String name = uniqueName();
        final String renamed = name + "new";
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String access = api.signIn(name, PASSWORD).text(ACCESS);
        final String id = api.profile(access).text(ID_PATH);

        assertThat(api.credentials().changeUsername(access, renamed, PASSWORD).status()).isEqualTo(NO_CONTENT);

        assertThat(api.profile(access).text(ID_PATH)).isEqualTo(id);
        assertThat(api.profile(access).text("$.username")).isEqualTo(renamed);
        assertThat(api.signIn(name, PASSWORD).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.signIn(renamed, PASSWORD).status()).isEqualTo(OK);
    }

    @Test
    default void shouldAskForRecentSignInBeforeDeletingAndDeleteAfterReauthenticating() throws InterruptedException {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final AccountAnswer pair = api.signIn(name, PASSWORD);

        Thread.sleep(stepUpWindow().plus(STALE_MARGIN).toMillis());
        final AccountAnswer refreshed = api.refresh(pair.text(REFRESH));
        final AccountAnswer stale = api.credentials().deleteAccount(refreshed.text(ACCESS));

        assertThat(stale.status()).isEqualTo(UNAUTHORIZED);
        assertThat(stale.header("WWW-Authenticate")).contains("insufficient_user_authentication");

        final AccountAnswer fresh = api.reauthenticate(refreshed.text(ACCESS), PASSWORD);
        assertThat(fresh.status()).isEqualTo(OK);
        assertThat(api.credentials().deleteAccount(fresh.text(ACCESS)).status()).isEqualTo(NO_CONTENT);

        assertThat(api.signIn(name, PASSWORD).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.profile(fresh.text(ACCESS)).status()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    default void shouldCountWrongPasswordOfReauthenticationAndRefuseIt() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String access = api.signIn(name, PASSWORD).text(ACCESS);

        assertThat(api.reauthenticate(access, NEWER_PASSWORD).status()).isEqualTo(UNAUTHORIZED);
        assertThat(api.profile(access).status()).isEqualTo(OK);
    }
}
