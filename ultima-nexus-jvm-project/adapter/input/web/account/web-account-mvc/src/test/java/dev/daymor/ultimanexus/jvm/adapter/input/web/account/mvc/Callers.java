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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

/**
 * What the controller tests share: the settings of a deployment, the tokens a caller holds and the pair a service
 * issues.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class Callers {

    /** The refresh cookie name. */
    static final String REFRESH_COOKIE = "__Secure-refresh_token";

    /** The mount path. */
    static final String MOUNT = "/api/auth";

    /** The value of a call from the page's own origin. */
    static final String SAME_ORIGIN = "same-origin";

    /** The password of the tests. */
    static final String PASSWORD = "pw";

    /** The attribute of an expired cookie. */
    static final String EXPIRED = "Max-Age=0";

    /** The refresh token the tests issue. */
    static final String REFRESH_TOKEN = "refresh-secret-value";

    /** The seconds an access token lives. */
    static final long LIFETIME = 900;

    /** The longest the controllers wait in the tests. */
    static final Duration CALL_TIMEOUT = Duration.ofMillis(300);

    /** The pair the services issue. */
    static final TokenResponse PAIR = new TokenResponse("access-value", REFRESH_TOKEN, LIFETIME);

    /** The settings of the tests. */
    static final AccountWebSettings SETTINGS
        = new AccountWebSettings(MOUNT, REFRESH_COOKIE, "__Secure-access_token", "/api", true, Duration.ofDays(30));

    /** The cookie builder of the tests. */
    static final AuthCookies COOKIES = new AuthCookies(SETTINGS);

    /** The claim naming the sign-in. */
    static final String SESSION_CLAIM = "sid";

    private Callers() {

        // Not instantiable
    }

    /**
     * The access token of an account signed in with a session.
     *
     * @param  account the account.
     * @return         the token.
     */
    static Jwt tokenOf(final UUID account) {

        return builder(account).claim(SESSION_CLAIM, UUID.randomUUID().toString()).build();
    }

    /**
     * The access token of an account whose sign-in is not named.
     *
     * @param  account the account.
     * @return         the token.
     */
    static Jwt tokenWithoutSession(final UUID account) {

        return builder(account).build();
    }

    /**
     * The status of an answer.
     *
     * @param  reply the answer.
     * @return       its status code.
     */
    static int statusOf(final ResponseEntity<Object> reply) {

        return reply.getStatusCode().value();
    }

    private static Jwt.Builder builder(final UUID account) {

        return Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .subject(account.toString())
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(LIFETIME));
    }
}
