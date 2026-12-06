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

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests how the caller is read from an access token: only a token naming an account by a well-formed identifier
 * acts for anyone, and a session that is named must be well formed too.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CallerTest {

    /** The lifetime of the tokens of the tests. */
    private static final long LIFETIME = 900;

    private static Jwt.Builder token() {

        return Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(LIFETIME));
    }

    @Test
    void shouldReadTheAccountAndTheSessionFromTheClaims() {

        final UUID account = UUID.randomUUID();
        final UUID session = UUID.randomUUID();

        final Caller caller = Caller.of(token().subject(account.toString()).claim("sid", session.toString()).build());

        assertThat(caller.accountId()).isEqualTo(account);
        assertThat(caller.sessionId()).isEqualTo(session);
        assertThat(caller.claims()).containsEntry("sid", session.toString());
    }

    @Test
    void shouldActForTokenThatNamesNoSession() {

        final Caller caller = Caller.of(token().subject(UUID.randomUUID().toString()).build());

        assertThat(caller.sessionId()).isNull();
    }

    @Test
    void shouldRefuseWhenThereIsNoToken() {

        assertThatThrownBy(() -> Caller.of(null)).isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldRefuseTokenWithoutSubject() {

        assertThatThrownBy(() -> Caller.of(token().claim("x", "y").build())).isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldRefuseSubjectThatIsNotAccountIdentifier() {

        assertThatThrownBy(() -> Caller.of(token().subject("malcolm").build()))
            .isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldRefuseSessionThatIsNotIdentifier() {

        assertThatThrownBy(
            () -> Caller.of(token().subject(UUID.randomUUID().toString()).claim("sid", "not-a-session").build()))
            .isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldKeepTheClaimsFromBeingChanged() {

        final Caller caller = Caller.of(token().subject(UUID.randomUUID().toString()).build());

        assertThatThrownBy(() -> caller.claims().put("roles", "ADMIN"))
            .isInstanceOf(UnsupportedOperationException.class);
    }
}
