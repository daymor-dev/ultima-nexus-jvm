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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The durable hand-off store over the real table: a code redeems once, whatever the number of racers, and never after
 * it expired.
 */
class FederatedHandoffIT extends StoreItSupport {

    /** The hash of a code. */
    private static final String HASH = "0f".repeat(32);

    /** The hash of another code. */
    private static final String OTHER_HASH = "a1".repeat(32);

    /** The characters of a PKCE challenge. */
    private static final int CHALLENGE_LENGTH = 43;

    /** The longest display name the table keeps. */
    private static final int NAME_LENGTH = 200;

    /** A display name longer than the column. */
    private static final int LONG_NAME = 300;

    /** How long a live code has left. */
    private static final Duration LEFT = Duration.ofSeconds(60);

    /** The client the code was issued to. */
    private static final String CLIENT = "sample-android";

    /** The redirect the code was sent to. */
    private static final String REDIRECT = "app.sample:/callback";

    /** The provider. */
    private static final String PROVIDER = "google";

    /** Counts the rows of the table that are spent. */
    private static final String SPENT = "SELECT count(*) FROM account_federated_code WHERE consumed_at IS NOT NULL";

    /** Reads the hash column. */
    private static final String HASHES = "SELECT code_hash FROM account_federated_code";

    private static FederatedHandoff handoff(final Duration left) {

        return handoff(left, "Malcolm", FederatedIntent.SIGN_IN);
    }

    private static FederatedHandoff handoff(final Duration left, final String name, final FederatedIntent intent) {

        return new FederatedHandoff(new FederatedIdentity(PROVIDER, "1084417", EMAIL, true, name, Map.of()), intent,
            CLIENT, REDIRECT, "c".repeat(CHALLENGE_LENGTH), HandoffStack.NOW.plus(left));
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldGiveBackWhatWasSavedAndNothingTheSecondTime(final HandoffStack stack) {

        final FederatedHandoff saved = handoff(LEFT);
        stack.saver().accept(HASH, saved);

        assertThat(stack.taker().apply(HASH)).isEqualTo(saved);
        assertThat(stack.taker().apply(HASH)).isNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldLetExactlyOneOfManyRacersTakeTheCode(final HandoffStack stack)
        throws InterruptedException, ExecutionException {

        stack.saver().accept(HASH, handoff(LEFT));
        final List<Callable<FederatedHandoff>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> stack.taker().apply(HASH));
        }

        assertThat(inParallel(racers)).filteredOn(taken -> taken != null).hasSize(1);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldRefuseTheCodeFromTheInstantItExpires(final HandoffStack stack) {

        stack.saver().accept(HASH, handoff(Duration.ZERO));
        stack.saver().accept(OTHER_HASH, handoff(Duration.ofMillis(1)));

        assertThat(stack.taker().apply(HASH)).isNull();
        assertThat(stack.taker().apply(OTHER_HASH)).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldRefuseTheCodeThatWasNeverIssued(final HandoffStack stack) {

        stack.saver().accept(HASH, handoff(LEFT));

        assertThat(stack.taker().apply(OTHER_HASH)).isNull();
        assertThat(stack.taker().apply(HASH)).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldKeepTheSpentCodeSpentSoReplayStaysRefused(final HandoffStack stack) {

        stack.saver().accept(HASH, handoff(LEFT));
        stack.taker().apply(HASH);

        assertThat(StoreDatabase.template().queryForObject(SPENT, Long.class)).isEqualTo(1L);
        assertThat(stack.taker().apply(HASH)).isNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldStoreOnlyTheHashItWasGiven(final HandoffStack stack) {

        stack.saver().accept(HASH, handoff(LEFT));

        assertThat(StoreDatabase.template().queryForList(HASHES, String.class)).containsExactly(HASH);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldCutTheDisplayNameThatIsLongerThanTheColumnInsteadOfRefusingTheSignIn(final HandoffStack stack) {

        stack.saver().accept(HASH, handoff(LEFT, "n".repeat(LONG_NAME), FederatedIntent.SIGN_IN));

        assertThat(stack.taker().apply(HASH).identity().name()).isEqualTo("n".repeat(NAME_LENGTH));
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldKeepTheConnectIntentAndAnIdentityWithoutAddressOrName(final HandoffStack stack) {

        final FederatedHandoff bare
            = new FederatedHandoff(new FederatedIdentity(PROVIDER, "42", null, false, null, Map.of()),
                FederatedIntent.CONNECT, CLIENT, REDIRECT, "d".repeat(CHALLENGE_LENGTH), HandoffStack.NOW.plus(LEFT));
        stack.saver().accept(HASH, bare);

        assertThat(stack.taker().apply(HASH)).isEqualTo(bare);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.HANDOFF_SOURCE)
    void shouldRefuseToKeepTwoHandOffsUnderOneHash(final HandoffStack stack) {

        stack.saver().accept(HASH, handoff(LEFT));

        assertThatThrownBy(() -> stack.saver().accept(HASH, handoff(LEFT))).isInstanceOf(RuntimeException.class);
        assertThat(stack.taker().apply(HASH)).isEqualTo(handoff(LEFT));
    }
}
