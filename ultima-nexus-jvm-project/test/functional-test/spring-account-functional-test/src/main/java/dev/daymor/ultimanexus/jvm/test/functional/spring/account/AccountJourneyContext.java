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

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the journeys need from the application under test: its port, the inbox its notification port records into,
 * its step-up window, and the constants and helpers the journeys share.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface AccountJourneyContext {

    /** A password that meets the policy. */
    String PASSWORD = "correct horse battery staple 42";

    /** Another password that meets the policy. */
    String NEWER_PASSWORD = "a different long passphrase 4711";

    /** The jsonpath of the access token. */
    String ACCESS = "$.accessToken";

    /** The jsonpath of the address in a profile. */
    String EMAIL_PATH = "$.email";

    /** The jsonpath of the identifier in a profile. */
    String ID_PATH = "$.id";

    /** The pause past the step-up window that makes a sign-in stale. */
    Duration STALE_MARGIN = Duration.ofMillis(750);

    /** The jsonpath of the refresh token. */
    String REFRESH = "$.refreshToken";

    /** The name of the refresh cookie. */
    String REFRESH_COOKIE = "__Secure-refresh_token";

    /** How many refreshes race in the concurrency journey. */
    int RACERS = 8;

    /** The longest the journeys wait for a race to finish. */
    Duration RACE_LIMIT = Duration.ofSeconds(60);

    /** The status of a request served. */
    int OK = 200;

    /** The status of a request accepted. */
    int ACCEPTED = 202;

    /** The status of a request served without a body. */
    int NO_CONTENT = 204;

    /** The status of a refused request. */
    int BAD_REQUEST = 400;

    /** The status of a caller that is not signed in. */
    int UNAUTHORIZED = 401;

    /** The status of a call the application will not serve. */
    int FORBIDDEN = 403;

    /**
     * The port the application listens on.
     *
     * @return the port.
     */
    int port();

    /**
     * The inbox the application's notification port records into.
     *
     * @return the inbox.
     */
    CapturedAccountMails mails();

    /**
     * The step-up window the application is configured with; the deletion journey waits it out, so keep it to a few
     * seconds.
     *
     * @return how recent a sign-in must be for a sensitive action.
     */
    Duration stepUpWindow();

    /**
     * The subjects the journeys wait for. The default is the module's English wording; an application with its own
     * {@code AccountMailComposer} overrides this with {@code AccountMailSubjects.of(composer)}.
     *
     * @return the subject of each mail the journeys read.
     */
    default AccountMailSubjects subjects() {

        return AccountMailSubjects.english();
    }

    /**
     * A name no other journey uses.
     *
     * @return the name, usable as a username and, with a domain, as an address.
     */
    default String uniqueName() {

        return JourneyNames.next();
    }

    /**
     * The address of a name.
     *
     * @param  name the name.
     * @return      the address.
     */
    default String addressOf(final String name) {

        return name + "@example.org";
    }

    /**
     * Registers an account and confirms its address.
     *
     * @param  name the username.
     * @return      the answer of the confirmation.
     */
    default AccountAnswer activate(final String name) {

        final AccountApi api = AccountApi.nativeClient(port());

        assertThat(api.register(name, addressOf(name), PASSWORD).status()).isEqualTo(ACCEPTED);
        return api.verifyEmail(mails().awaitCode(addressOf(name), subjects().confirm()));
    }
}
