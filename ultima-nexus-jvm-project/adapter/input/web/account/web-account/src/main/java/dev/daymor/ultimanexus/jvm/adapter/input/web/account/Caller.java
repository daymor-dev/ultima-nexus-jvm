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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.TokenIssuer;

/**
 * The signed-in account a request acts for, read from its access token.
 *
 * {@snippet :
 *
 * Caller caller = Caller.of(jwt);
 * }
 *
 * @param  accountId the account, from the {@code sub} claim.
 * @param  sessionId the sign-in, from the {@code sid} claim, or {@code null} for a token that names none.
 * @param  claims    the verified claims, for the step-up check.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record Caller(UUID accountId, @Nullable UUID sessionId, Map<String, Object> claims) {

    /**
     * Canonical constructor copying the claims.
     *
     * @param accountId the account.
     * @param sessionId the sign-in, or {@code null}.
     * @param claims    the verified claims.
     */
    public Caller {

        claims = Collections.unmodifiableMap(new LinkedHashMap<>(claims));
    }

    /**
     * Reads the caller from the verified token.
     *
     * @param  jwt the access token, or {@code null} when the request was authenticated some other way.
     * @return     the caller.
     */
    public static Caller of(final @Nullable Jwt jwt) {

        if (jwt == null || jwt.getSubject() == null) {

            throw new SignInRefusedException();
        }

        final UUID account = parse(jwt.getSubject());
        final String session = jwt.getClaimAsString(TokenIssuer.SESSION_CLAIM);

        if (account == null || session != null && parse(session) == null) {

            throw new SignInRefusedException();
        }
        return new Caller(account, sessionOf(session), jwt.getClaims());
    }

    private static @Nullable UUID parse(final String value) {

        try {

            return UUID.fromString(value);
        } catch (final IllegalArgumentException malformed) {

            return null;
        }
    }

    private static @Nullable UUID sessionOf(final @Nullable String session) {

        if (session == null) {

            return null;
        }
        return parse(session);
    }
}
