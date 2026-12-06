/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Decision D5: the access token's subject is the account identifier and never the username, with roles, display
 * name, session generation and authentication time beside it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TokenClaimsTest {

    /** The role everybody has. */
    private static final String USER = "USER";

    /** A second role. */
    private static final String ADMIN = "ADMIN";

    /** A third role. */
    private static final String AUDITOR = "AUDITOR";

    /** The claim the token's subject is read from. */
    private static final String SUBJECT = "sub";

    @Test
    void subjectIsAccountId() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        final Jwt claims = fixture.decode(fixture.signInAs(AccountFixture.USERNAME).accessToken());

        assertThat(claims.getSubject()).isEqualTo(account.id().toString()).isNotEqualTo(account.username());
        assertThat(claims.<String>getClaim(TokenIssuer.USERNAME_CLAIM)).isEqualTo(AccountFixture.USERNAME);
    }

    @Test
    void shouldCarryRolesGenerationSessionAndAuthenticationTime() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();

        final Jwt claims = fixture.decode(fixture.signInAs(AccountFixture.USERNAME).accessToken());

        assertThat(claims.<List<String>>getClaim(TokenIssuer.ROLES_CLAIM)).containsExactly(USER);
        assertThat(claims.<Number>getClaim(TokenIssuer.VERSION_CLAIM).longValue()).isZero();
        assertThat(UUID.fromString(claims.getClaim(TokenIssuer.SESSION_CLAIM))).isNotNull();
        assertThat(claims.<Number>getClaim(TokenIssuer.AUTH_TIME_CLAIM).longValue())
            .isEqualTo(fixture.clock.instant().getEpochSecond());
        assertThat(claims.getIssuedAt()).isEqualTo(fixture.clock.instant());
        assertThat(claims.getExpiresAt()).isEqualTo(fixture.clock.instant().plus(fixture.settings.accessLifetime()));
    }

    @Test
    void shouldSortRolesSoTwoTokensOfOneAccountAgree() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        fixture.accounts.put(new Account(account.id(), account.username(), account.email(), AccountStatus.ACTIVE,
            account.passwordHash(), Set.of(USER, ADMIN, AUDITOR), account.emailVerifiedAt()));

        final Jwt claims = fixture.decode(fixture.signInAs(AccountFixture.USERNAME).accessToken());

        assertThat(claims.<List<String>>getClaim(TokenIssuer.ROLES_CLAIM)).containsExactly(ADMIN, AUDITOR, USER);
    }

    @Test
    void oldTokenNeverResolvesToNewHolderOfName() {

        final AccountFixture fixture = new AccountFixture();
        final Account original = fixture.activeAccount();
        final TokenResponse issuedBeforeTheRename = fixture.signInAs(AccountFixture.USERNAME);
        fixture.accounts.put(new Account(original.id(), "renamed", original.email(), AccountStatus.ACTIVE,
            original.passwordHash(), original.roles(), original.emailVerifiedAt()));
        final Account newHolder = fixture.account(AccountFixture.USERNAME, AccountStatus.ACTIVE);

        final Jwt claims = fixture.decode(issuedBeforeTheRename.accessToken());

        assertThat(claims.getSubject()).isEqualTo(original.id().toString()).isNotEqualTo(newHolder.id().toString());
        assertThat(Publishers.await(fixture.check.accepts(claims.getClaims()))).isTrue();
        assertThat(claims.getClaims().get(SUBJECT)).isEqualTo(original.id().toString());
    }

    @Test
    void shouldCarryNoAuthenticationTimeWhenTheSignInIsUnknown() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        final String token = fixture.issuer.accessToken(account, UUID.randomUUID(), 0L, null);

        assertThat(fixture.decode(token).getClaims()).doesNotContainKey(TokenIssuer.AUTH_TIME_CLAIM);
    }
}
