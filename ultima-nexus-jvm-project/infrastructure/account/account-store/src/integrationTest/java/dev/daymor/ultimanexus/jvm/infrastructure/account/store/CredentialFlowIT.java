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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegisterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The credential flows over the real tables and the production background runner: what a stranger can learn from
 * registering with an address that is taken, and the whole journey of an account.
 */
class CredentialFlowIT extends StoreItSupport {

    /** The username of a second registrant. */
    private static final String SOMEONE_ELSE = "someone-else";

    /** The username of a new person. */
    private static final String NEW_NAME = "newperson";

    /** The password of a new person; it meets the policy. */
    private static final String NEW_PASSWORD = "mxkzqvbrwtjnhcdpfs";

    /** The password after a reset; it meets the policy. */
    private static final String RESET_PASSWORD = "tbwqmxnzkjrhcvdgyl";

    /** The address of a new person. */
    private static final String NEW_ADDRESS = "new.person@example.org";

    private static RegisterRequest request(final String username, final String email) {

        return new RegisterRequest(username, email, NEW_PASSWORD, Locale.ENGLISH);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void registerWithExistingAddressMailsTheOwnerAndReturnsTheSame(final Stores stores) throws InterruptedException {

        final CapturedMails mails = new CapturedMails();
        final FlowServices flows = FlowServices.over(stores, mails);
        final Account owner = await(stores.directory().create(newAccount(USERNAME, EMAIL)));

        final Object existing = await(flows.registration().register(request(SOMEONE_ELSE, EMAIL)));
        final Object fresh = await(flows.registration().register(request(NEW_NAME, NEW_ADDRESS)));

        assertThat(existing).as("the same answer, whether or not the address is taken").isEqualTo(fresh).isNull();
        final Notification notice = mails.awaitMails(EMAIL, 1).get(0);
        assertThat(notice.subject()).isEqualTo("Your email address is already registered");
        assertThat(notice.textBody()).doesNotContainPattern("[0-9a-f]{64}");
        final Notification confirmation = mails.awaitMails(NEW_ADDRESS, 1).get(0);
        assertThat(confirmation.subject()).isEqualTo("Confirm your email address");
        assertThat(mails.to(EMAIL)).as("exactly one mail reached the owner").hasSize(1);
        assertThat(await(stores.directory().findByUsername(SOMEONE_ELSE))).isNull();
        assertThat(await(stores.directory().findById(owner.id())).passwordHash()).isEqualTo(owner.passwordHash());
        assertThat(await(stores.directory().count())).isEqualTo(2L);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldCarryAnAccountThroughRegistrationResetAndDeletion(final Stores stores) throws InterruptedException {

        final CapturedMails mails = new CapturedMails();
        final FlowServices flows = FlowServices.over(stores, mails);

        await(flows.registration().register(request(NEW_NAME, NEW_ADDRESS)));
        final String confirmation = mails.codeIn(mails.awaitMails(NEW_ADDRESS, 1).get(0));
        await(flows.registration().verifyEmail(confirmation));
        final TokenResponse session = await(flows.signIn().signIn(new SignInRequest(NEW_NAME, NEW_PASSWORD)));
        assertThat(session.accessToken()).isNotBlank();

        await(flows.recovery().forgot(NEW_ADDRESS, Locale.ENGLISH));
        final String resetCode = mails.codeIn(mails.awaitMails(NEW_ADDRESS, 2).get(1));
        await(flows.recovery().reset(resetCode, RESET_PASSWORD, Locale.ENGLISH));
        assertThatThrownBy(() -> await(flows.signIn().signIn(new SignInRequest(NEW_NAME, NEW_PASSWORD))))
            .isInstanceOf(SignInRefusedException.class);
        final TokenResponse again = await(flows.signIn().signIn(new SignInRequest(NEW_NAME, RESET_PASSWORD)));
        final Account account = await(stores.directory().findByUsername(NEW_NAME));

        await(flows.deletion().delete(account.id(), Map.of(), RESET_PASSWORD));

        assertThat(again.refreshToken()).isNotBlank();
        assertThat(await(stores.directory().findByUsername(NEW_NAME))).isNull();

        for (final String table: List.of("local_account", "local_account_role", "account_sign_in_state",
            "account_sign_in", "account_refresh_token", "account_one_time_token", "account_federated_link")) {

            assertThat(StoreDatabase.template().queryForObject("SELECT count(*) FROM " + table, Integer.class))
                .as(table)
                .isZero();
        }
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void concurrentConfirmationOfOneCodeHasOneWinner(final Stores stores)
        throws InterruptedException, ExecutionException {

        final CapturedMails mails = new CapturedMails();
        final FlowServices flows = FlowServices.over(stores, mails);
        await(flows.registration().register(request(NEW_NAME, NEW_ADDRESS)));
        final String code = mails.codeIn(mails.awaitMails(NEW_ADDRESS, 1).get(0));
        final List<Callable<Boolean>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> {

                try {

                    await(flows.registration().verifyEmail(code));
                    return true;
                } catch (final OneTimeTokenRefusedException refused) {

                    return false;
                }
            });
        }

        assertThat(inParallel(racers)).filteredOn(Boolean::booleanValue).hasSize(1);
    }
}
