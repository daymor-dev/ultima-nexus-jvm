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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for the account records: defensive copies, secrets that never print, and the lifetimes they decide.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountContractsTest {

    /** The username the tests use. */
    private static final String NAME = "malcolm";

    /** The role the tests use. */
    private static final String USER = "USER";

    /** The seconds an access token lives in the tests. */
    private static final long LIFETIME = 900;

    /** The minutes of a step-up window in the tests. */
    private static final long WINDOW = 5;

    /** A username one character longer than the policy allows. */
    private static final int TOO_LONG = 65;

    /** A hash that must never appear in a log line. */
    private static final String HASH = "{argon2}$argon2id$v=19$m=19456,t=2,p=1$c2FsdA$aGFzaA";

    /** A secret that must never appear in a log line. */
    private static final String SECRET = "s3cr3t-value-0123456789";

    /** The instant the tests start from. */
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private static Account account(final Set<String> roles) {

        return new Account(UUID.randomUUID(), NAME, "m@example.org", AccountStatus.ACTIVE, HASH, roles, NOW);
    }

    @Test
    void shouldCopyTheRolesSoCallerCannotChangeThemLater() {

        final Set<String> roles = new HashSet<>(Set.of(USER));
        final Account account = account(roles);

        roles.add("ADMIN");

        assertThat(account.roles()).containsExactly(USER);
    }

    @Test
    void shouldNeverPrintThePasswordHashOfAnAccount() {

        assertThat(account(Set.of()).toString()).doesNotContain(HASH).contains(NAME);
    }

    @Test
    void shouldTellWhetherAnAccountHasPassword() {

        final Account federated
            = new Account(UUID.randomUUID(), "fed", null, AccountStatus.ACTIVE, null, Set.of(), null);

        assertThat(federated.hasPassword()).isFalse();
        assertThat(account(Set.of()).hasPassword()).isTrue();
    }

    @Test
    void shouldRequireTheIdentifierOfAnAccount() {

        assertThatNullPointerException()
            .isThrownBy(() -> new Account(null, NAME, null, AccountStatus.ACTIVE, null, Set.of(), null));
    }

    @Test
    void shouldNeverPrintTheSecretsOfRequestOrResponse() {

        assertThat(new SignInRequest(NAME, SECRET).toString()).doesNotContain(SECRET);
        assertThat(new TokenResponse(SECRET, SECRET, LIFETIME).toString()).doesNotContain(SECRET);
        assertThat(new BootstrapAdministrator("admin", null, SECRET, Set.of()).toString()).doesNotContain(SECRET);
        assertThat(new NewAccount(NAME, null, AccountStatus.PENDING, HASH, Set.of(), null).toString())
            .doesNotContain(HASH);
        assertThat(
            new StoredRefreshToken(UUID.randomUUID(), UUID.randomUUID(), SECRET, NOW, NOW, null, false).toString())
            .doesNotContain(SECRET);
    }

    @Test
    void shouldLockUntilAnInstantAndNotAfter() {

        final SignInState locked = new SignInState(UUID.randomUUID(), 4, NOW.plusSeconds(1), 0L);

        assertThat(locked.isLockedAt(NOW)).isTrue();
        assertThat(locked.isLockedAt(NOW.plusSeconds(1))).isFalse();
        assertThat(SignInState.initial(UUID.randomUUID()).isLockedAt(NOW)).isFalse();
    }

    @Test
    void shouldAcceptRefreshTokenOnlyWhileUnspentUnrevokedAndInsideBothLifetimes() {

        final UUID id = UUID.randomUUID();
        final Instant idleEnd = NOW.plusSeconds(100);
        final Instant familyEnd = NOW.plusSeconds(200);

        assertThat(new StoredRefreshToken(id, id, "h", idleEnd, familyEnd, null, false).isUsableAt(NOW)).isTrue();
        assertThat(new StoredRefreshToken(id, id, "h", idleEnd, familyEnd, NOW, false).isUsableAt(NOW)).isFalse();
        assertThat(new StoredRefreshToken(id, id, "h", idleEnd, familyEnd, null, true).isUsableAt(NOW)).isFalse();
        assertThat(new StoredRefreshToken(id, id, "h", idleEnd, familyEnd, null, false).isUsableAt(idleEnd)).isFalse();
        assertThat(new StoredRefreshToken(id, id, "h", familyEnd, idleEnd, null, false).isUsableAt(idleEnd))
            .as("the family's end stops a token whose own lifetime is longer")
            .isFalse();
    }

    @Test
    void shouldCarryTheStepUpWindowOfTheChallenge() {

        final StepUpRequiredException refusal = new StepUpRequiredException(Duration.ofMinutes(WINDOW));

        assertThat(refusal.maxAge()).isEqualTo(Duration.ofMinutes(WINDOW));
        assertThat(refusal.getCode()).isEqualTo("insufficient_user_authentication");
    }

    @Test
    void shouldRefuseWithoutSayingWhy() {

        assertThat(new SignInRefusedException().getMessage()).doesNotContainIgnoringCase("locked")
            .doesNotContainIgnoringCase("unknown")
            .doesNotContainIgnoringCase("disabled");
        assertThat(new AccountConflictException().getMessage()).doesNotContainIgnoringCase("username")
            .doesNotContainIgnoringCase("email");
    }

    @Test
    void shouldDefaultThePolicyToOpenRegistrationAndTheUserRole() {

        final AccountPolicy policy = new AccountPolicy() {};

        assertThat(policy.registrationOpen()).isTrue();
        assertThat(policy.defaultRoles()).containsExactly(USER);
        assertThat(policy.bootstrapAdministrator()).isEmpty();
        assertThat(policy.usernameViolation(NAME)).isEqualTo(Optional.empty());
        assertThat(policy.usernameViolation("ab")).isPresent();
        assertThat(policy.usernameViolation("x".repeat(TOO_LONG))).isPresent();
        assertThat(policy.usernameViolation(" malcolm")).isPresent();
    }

    @Test
    void shouldIgnoreEveryEventByDefault() {

        AccountEvents.NONE.publish(new AccountEvent(AccountEventType.SIGN_IN_FAILED, null, NOW));
    }

    @Test
    void shouldCarryNoOriginUnlessTheEventNamesOne() {

        assertThat(new AccountEvent(AccountEventType.SIGN_IN_FAILED, null, NOW).origin()).isNull();
        assertThat(new AccountEvent(AccountEventType.FEDERATED_LINKED, null, NOW, AccountEventOrigin.SIGN_IN).origin())
            .isEqualTo(AccountEventOrigin.SIGN_IN);
    }
}
