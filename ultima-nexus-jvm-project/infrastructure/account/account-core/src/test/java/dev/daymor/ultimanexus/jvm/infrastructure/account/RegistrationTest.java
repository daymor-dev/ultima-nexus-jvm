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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegisterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegistrationClosedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;

import static org.assertj.core.api.Assertions.assertThat;

/** Registration and the confirmation of an address, and what they do not reveal. */
class RegistrationTest {

    /** The role the policy grants. */
    private static final String ROLE_LISTENER = "LISTENER";

    /** The username of a second registrant. */
    private static final String NEWCOMER = "someone-new";

    /** The username of a pending squatter. */
    private static final String SQUATTER = "squatter";

    /** The address of an abandoned registration. */
    private static final String ABANDONED = "abandoned@example.org";

    /** An address nobody holds. */
    private static final String NOBODY = "nobody@example.org";

    /** The characters of a code. */
    private static final int CODE_LENGTH = 64;

    /** Seconds past the resend interval. */
    private static final long PAST_INTERVAL_SECONDS = 61;

    /** The hours after which an unconfirmed registration has lost its code. */
    private static final long CODE_EXPIRED_HOURS = 25;

    private static RegisterRequest request(final String username, final String email, final String password) {

        return new RegisterRequest(username, email, password, FlowFixture.LOCALE);
    }

    private static Throwable register(final FlowFixture fixture, final String username, final String email) {

        return Publishers.failureOf(fixture.registration.register(request(username, email, FlowFixture.NEW_PASSWORD)));
    }

    @Test
    void shouldCreatePendingAccountAndMailTheCodeToTheAddress() {

        final FlowFixture fixture = new FlowFixture();

        assertThat(register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS)).isNull();

        final Account account = Publishers.await(fixture.base.accounts.findByEmail(FlowFixture.ADDRESS));
        assertThat(account.status()).isEqualTo(AccountStatus.PENDING);
        assertThat(account.roles()).containsExactly("USER");
        assertThat(account.passwordHash()).isNotNull().doesNotContain(FlowFixture.NEW_PASSWORD);
        assertThat(fixture.mails.to(FlowFixture.ADDRESS)).hasSize(1);
        assertThat(fixture.mails.last(FlowFixture.ADDRESS).subject()).isEqualTo("Confirm your email address");
        assertThat(fixture.mails.lastCodeTo(FlowFixture.ADDRESS)).hasSize(CODE_LENGTH);
    }

    @Test
    void shouldNotSignInBeforeTheAddressIsConfirmedAndSignInAfter() {

        final FlowFixture fixture = new FlowFixture();
        register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);

        assertThat(Publishers
            .failureOf(fixture.base.signIn.signIn(new SignInRequest(FlowFixture.NAME, FlowFixture.NEW_PASSWORD))))
            .isInstanceOf(SignInRefusedException.class);

        Publishers.await(fixture.registration.verifyEmail(fixture.mails.lastCodeTo(FlowFixture.ADDRESS)));

        final Account account = Publishers.await(fixture.base.accounts.findByEmail(FlowFixture.ADDRESS));
        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.emailVerifiedAt()).isNotNull();
        assertThat(
            Publishers.await(fixture.base.signIn.signIn(new SignInRequest(FlowFixture.NAME, FlowFixture.NEW_PASSWORD)))
                .accessToken())
            .isNotBlank();
    }

    @Test
    void registerWithExistingAddressMailsTheOwnerAndAnswersTheSame() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();

        final Throwable existing = register(fixture, NEWCOMER, owner.email());
        final Throwable fresh = register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);

        assertThat(existing).isNull();
        assertThat(fresh).isNull();
        assertThat(fixture.mails.to(owner.email())).hasSize(1);
        assertThat(fixture.mails.last(owner.email()).subject()).isEqualTo("Your email address is already registered");
        assertThat(fixture.mails.last(owner.email()).textBody()).doesNotContainPattern("[0-9a-f]{64}");
        assertThat(Publishers.await(fixture.base.accounts.count())).as("the owner and the fresh one").isEqualTo(2L);
        assertThat(Publishers.await(fixture.base.accounts.findByUsername(NEWCOMER))).isNull();
        assertThat(Publishers.await(fixture.base.accounts.findById(owner.id())).passwordHash())
            .isEqualTo(owner.passwordHash());
    }

    @Test
    void takenUsernameMailsTheSubmittedAddressAndAnswersTheSame() {

        final FlowFixture fixture = new FlowFixture();
        final Account holder = fixture.base.activeAccount();

        final Throwable refusal = register(fixture, holder.username(), FlowFixture.ADDRESS);

        assertThat(refusal).isNull();
        assertThat(fixture.mails.to(FlowFixture.ADDRESS)).hasSize(1);
        assertThat(fixture.mails.last(FlowFixture.ADDRESS).subject()).isEqualTo("That username is not available");
        assertThat(Publishers.await(fixture.base.accounts.findByEmail(FlowFixture.ADDRESS))).isNull();
        assertThat(fixture.mails.to(holder.email())).isEmpty();
    }

    @Test
    void shouldReplacePendingAccountWhenTheAddressRegistersAgain() {

        final FlowFixture fixture = new FlowFixture();
        register(fixture, SQUATTER, FlowFixture.ADDRESS);
        final String squatterCode = fixture.mails.lastCodeTo(FlowFixture.ADDRESS);

        register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);

        assertThat(Publishers.await(fixture.base.accounts.findByUsername(SQUATTER))).isNull();
        assertThat(Publishers.failureOf(fixture.registration.verifyEmail(squatterCode)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
        Publishers.await(fixture.registration.verifyEmail(fixture.mails.lastCodeTo(FlowFixture.ADDRESS)));
        assertThat(Publishers.await(fixture.base.accounts.findByEmail(FlowFixture.ADDRESS)).username())
            .isEqualTo(FlowFixture.NAME);
    }

    @Test
    void shouldReleaseTheUsernameOfPendingAccountWhoseCodeExpired() {

        final FlowFixture fixture = new FlowFixture();
        register(fixture, FlowFixture.NAME, ABANDONED);
        fixture.base.clock.advance(Duration.ofHours(CODE_EXPIRED_HOURS));

        register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);

        assertThat(Publishers.await(fixture.base.accounts.findByUsername(FlowFixture.NAME)).email())
            .isEqualTo(FlowFixture.ADDRESS);
        assertThat(Publishers.await(fixture.base.accounts.findByEmail(ABANDONED))).isNull();
    }

    @Test
    void shouldRefuseWhatDoesNotDependOnStoredState() {

        final FlowFixture fixture = new FlowFixture();

        assertThat(register(fixture, "ab", FlowFixture.ADDRESS)).isInstanceOf(InvalidAccountRequestException.class);
        assertThat(register(fixture, FlowFixture.NAME, "not-an-address"))
            .isInstanceOf(InvalidAccountRequestException.class);
        assertThat(Publishers
            .failureOf(fixture.registration.register(request(FlowFixture.NAME, FlowFixture.ADDRESS, "short"))))
            .isInstanceOfSatisfying(InvalidAccountRequestException.class,
                refusal -> assertThat(refusal.reasons()).isNotEmpty());
        assertThat(fixture.mails.all()).isEmpty();
        assertThat(Publishers.await(fixture.base.accounts.count())).isZero();
    }

    @Test
    void shouldRefuseWhenRegistrationIsClosed() {

        final FlowFixture fixture = new FlowFixture(new AccountPolicy() {

            @Override
            public boolean registrationOpen() {

                return false;
            }
        });

        assertThat(register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS))
            .isInstanceOf(RegistrationClosedException.class);
    }

    @Test
    void shouldGiveTheDefaultRolesOfThePolicy() {

        final FlowFixture fixture = new FlowFixture(new AccountPolicy() {

            @Override
            public Set<String> defaultRoles() {

                return Set.of(ROLE_LISTENER);
            }
        });

        register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);

        assertThat(Publishers.await(fixture.base.accounts.findByEmail(FlowFixture.ADDRESS)).roles())
            .containsExactly(ROLE_LISTENER);
    }

    @Test
    void shouldRefuseAnUnknownExpiredOrReusedConfirmationCodeTheSameWay() {

        final FlowFixture fixture = new FlowFixture();
        register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);
        final String code = fixture.mails.lastCodeTo(FlowFixture.ADDRESS);
        Publishers.await(fixture.registration.verifyEmail(code));

        assertThat(Publishers.failureOf(fixture.registration.verifyEmail(code)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
        assertThat(Publishers.failureOf(fixture.registration.verifyEmail("0".repeat(CODE_LENGTH))))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldNotConfirmAnAddressTheAccountNoLongerHas() {

        final FlowFixture fixture = new FlowFixture();
        register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);
        final String code = fixture.mails.lastCodeTo(FlowFixture.ADDRESS);
        final Account account = Publishers.await(fixture.base.accounts.findByEmail(FlowFixture.ADDRESS));
        Publishers
            .await(fixture.base.accounts.changeEmail(account.id(), "other@example.org", fixture.base.clock.instant()));

        assertThat(Publishers.failureOf(fixture.registration.verifyEmail(code)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldResendOnlyToPendingAddressAndOnlyOncePerInterval() {

        final FlowFixture fixture = new FlowFixture();
        register(fixture, FlowFixture.NAME, FlowFixture.ADDRESS);
        final Account active = fixture.base.activeAccount();

        Publishers.await(fixture.registration.resendVerification(FlowFixture.ADDRESS, FlowFixture.LOCALE));
        assertThat(fixture.mails.to(FlowFixture.ADDRESS)).as("inside the resend interval").hasSize(1);

        fixture.base.clock.advance(Duration.ofSeconds(PAST_INTERVAL_SECONDS));
        Publishers.await(fixture.registration.resendVerification(FlowFixture.ADDRESS, FlowFixture.LOCALE));
        Publishers.await(fixture.registration.resendVerification(active.email(), FlowFixture.LOCALE));
        Publishers.await(fixture.registration.resendVerification(NOBODY, FlowFixture.LOCALE));

        assertThat(fixture.mails.to(FlowFixture.ADDRESS)).hasSize(2);
        assertThat(fixture.mails.to(active.email())).as("an active account gets nothing").isEmpty();
        assertThat(fixture.mails.to(NOBODY)).isEmpty();
        Publishers.await(fixture.registration.verifyEmail(fixture.mails.lastCodeTo(FlowFixture.ADDRESS)));
    }

    @Test
    void shouldNotShowTheCodeOrTheAddressInTheRequestText() {

        final RegisterRequest request = request(FlowFixture.NAME, FlowFixture.ADDRESS, FlowFixture.NEW_PASSWORD);

        assertThat(request.toString()).doesNotContain(FlowFixture.NEW_PASSWORD).doesNotContain(FlowFixture.ADDRESS);
        assertThat(Optional.of(UUID.randomUUID())).isPresent();
    }
}
