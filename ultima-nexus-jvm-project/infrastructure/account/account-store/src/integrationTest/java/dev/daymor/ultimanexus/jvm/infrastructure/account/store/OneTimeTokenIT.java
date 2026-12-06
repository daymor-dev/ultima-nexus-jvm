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

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;

import static org.assertj.core.api.Assertions.assertThat;

/** The one-time codes over the real tables: one winner per code, whatever the number of racers. */
class OneTimeTokenIT extends StoreItSupport {

    /** The characters of a code hash. */
    private static final int CODE_LENGTH = 64;

    /** The minutes of half an hour. */
    private static final long HALF_HOUR = 30;

    /** The purpose the tests redeem for. */
    private static final String RESET = "PASSWORD_RESET";

    /** Another purpose. */
    private static final String VERIFY = "EMAIL_VERIFICATION";

    /** The hash of the first code. */
    private static final String HASH = "a".repeat(CODE_LENGTH);

    /** The hash of the second code. */
    private static final String OTHER_HASH = "b".repeat(CODE_LENGTH);

    private static StoredOneTimeToken code(
        final UUID account, final String purpose, final String hash, final Duration lifetime, final String email) {

        final Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        return new StoredOneTimeToken(account, purpose, hash, now.plus(lifetime), null, email, now);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRoundTripCodeWithAndWithoutAnAddress(final Stores stores) {

        final UUID account = UUID.randomUUID();
        final StoredOneTimeToken withAddress
            = code(account, RESET, HASH, Duration.ofMinutes(HALF_HOUR), "m@example.org");
        await(stores.oneTimeTokens().save(withAddress));
        await(stores.oneTimeTokens().save(code(account, VERIFY, OTHER_HASH, Duration.ofMinutes(HALF_HOUR), null)));

        assertThat(await(stores.oneTimeTokens().findByHash(HASH))).isEqualTo(withAddress);
        assertThat(await(stores.oneTimeTokens().findByHash(OTHER_HASH)).email()).isNull();
        assertThat(await(stores.oneTimeTokens().findByHash("c".repeat(CODE_LENGTH)))).isNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void claimIsWonByExactlyOneCaller(final Stores stores) throws InterruptedException, ExecutionException {

        await(stores.oneTimeTokens().save(code(UUID.randomUUID(), RESET, HASH, Duration.ofMinutes(HALF_HOUR), null)));
        final List<Callable<Boolean>> claims = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            claims.add(() -> await(stores.oneTimeTokens().claim(HASH, RESET, Instant.now())));
        }

        assertThat(inParallel(claims)).filteredOn(Boolean::booleanValue).hasSize(1);
        assertThat(await(stores.oneTimeTokens().findByHash(HASH)).consumedAt()).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldNotClaimAnExpiredCodeOrOneOfAnotherPurpose(final Stores stores) {

        await(stores.oneTimeTokens().save(code(UUID.randomUUID(), RESET, HASH, Duration.ofMinutes(HALF_HOUR), null)));
        await(stores.oneTimeTokens()
            .save(code(UUID.randomUUID(), RESET, OTHER_HASH, Duration.ofMinutes(HALF_HOUR), null)));

        assertThat(await(stores.oneTimeTokens().claim(HASH, VERIFY, Instant.now()))).isFalse();
        assertThat(await(stores.oneTimeTokens().claim(OTHER_HASH, RESET, Instant.now().plus(Duration.ofHours(1)))))
            .isFalse();
        assertThat(await(stores.oneTimeTokens().claim(HASH, RESET, Instant.now()))).isTrue();
        assertThat(await(stores.oneTimeTokens().claim(HASH, RESET, Instant.now()))).isFalse();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldSupersedeOnlyTheUnusedCodesOfOneAccountAndPurpose(final Stores stores) {

        final UUID account = UUID.randomUUID();
        await(stores.oneTimeTokens().save(code(account, RESET, HASH, Duration.ofMinutes(HALF_HOUR), null)));
        await(stores.oneTimeTokens().save(code(account, VERIFY, OTHER_HASH, Duration.ofMinutes(HALF_HOUR), null)));
        await(stores.oneTimeTokens()
            .save(code(UUID.randomUUID(), RESET, "c".repeat(CODE_LENGTH), Duration.ofMinutes(HALF_HOUR), null)));

        await(stores.oneTimeTokens().supersede(account, RESET, Instant.now()));

        assertThat(await(stores.oneTimeTokens().claim(HASH, RESET, Instant.now()))).isFalse();
        assertThat(await(stores.oneTimeTokens().claim(OTHER_HASH, VERIFY, Instant.now()))).isTrue();
        assertThat(await(stores.oneTimeTokens().claim("c".repeat(CODE_LENGTH), RESET, Instant.now()))).isTrue();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldReportWhenTheLatestCodeWasIssuedAndDeleteThemAll(final Stores stores) {

        final UUID account = UUID.randomUUID();

        assertThat(await(stores.oneTimeTokens().latestIssuedAt(account, RESET))).isNull();

        final StoredOneTimeToken issued = code(account, RESET, HASH, Duration.ofMinutes(HALF_HOUR), null);
        await(stores.oneTimeTokens().save(issued));
        assertThat(await(stores.oneTimeTokens().latestIssuedAt(account, RESET))).isEqualTo(issued.createdAt());
        assertThat(await(stores.oneTimeTokens().latestIssuedAt(account, VERIFY))).isNull();

        await(stores.oneTimeTokens().deleteAllOf(account));
        assertThat(await(stores.oneTimeTokens().findByHash(HASH))).isNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldFindTheLatestOpenCodeOfOneAccountAndPurpose(final Stores stores) {

        final UUID account = UUID.randomUUID();
        final Instant now = Instant.now();

        assertThat(await(stores.oneTimeTokens().findOpen(account, RESET, now))).isNull();

        final StoredOneTimeToken first = code(account, RESET, HASH, Duration.ofMinutes(HALF_HOUR), "first@example.org");
        await(stores.oneTimeTokens().save(first));
        assertThat(await(stores.oneTimeTokens().findOpen(account, RESET, now))).isEqualTo(first);
        assertThat(await(stores.oneTimeTokens().findOpen(account, VERIFY, now))).isNull();
        assertThat(await(stores.oneTimeTokens().findOpen(UUID.randomUUID(), RESET, now))).isNull();
        assertThat(await(stores.oneTimeTokens().findOpen(account, RESET, now.plus(Duration.ofHours(1)))))
            .as("an expired code is not open")
            .isNull();

        await(stores.oneTimeTokens().claim(HASH, RESET, now));
        assertThat(await(stores.oneTimeTokens().findOpen(account, RESET, now))).as("a redeemed code is not open")
            .isNull();
    }
}
