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

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Flow;
import java.util.concurrent.Future;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordHashing;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SessionGenerationCheck;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.TokenIssuer;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * What the account store integration tests share: one PostgreSQL container, a blocking and a reactive stack over it
 * and the helpers that wait for a publisher or run callers in parallel.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StoreItSupport {

    /** How long a blocking read of a publisher may take. */
    static final Duration WAIT = Duration.ofSeconds(60);

    /** How many callers act at once. */
    static final int RACERS = 16;

    /** The password of the accounts the tests create. */
    static final String PASSWORD = "kqzvmwxjhdbpfturgn";

    /** The username most tests create. */
    static final String USERNAME = "Malcolm";

    /** The username in lower case. */
    static final String LOWERED = "malcolm";

    /** The username in upper case. */
    static final String SHOUTED = "MALCOLM";

    /** An address. */
    static final String EMAIL = "m@example.org";

    /** Another address. */
    static final String OTHER_EMAIL = "other@example.org";

    /** A hash a test stores. */
    static final String REPLACEMENT = "{argon2}new";

    /** The role everybody has. */
    static final String USER = "USER";

    /** The role of an administrator. */
    static final String ADMIN = "ADMIN";

    /** The bytes of the signing key of the tests. */
    private static final int KEY_BYTES = 32;

    /** The seconds a test token lives. */
    private static final long IDLE_SECONDS = 3_600;

    /** The seconds a test family lives. */
    private static final long FAMILY_SECONDS = 7_200;

    /** The signing key of the tests, generated for the run. */
    private static final SecretKey SIGNING_KEY = key();

    @BeforeEach
    void createTheTables() {

        StoreDatabase.reset();
    }

    static <T> T await(final Flow.Publisher<T> publisher) {

        return ReactorFlow.toMono(publisher).block(WAIT);
    }

    static <T> List<T> inParallel(final List<Callable<T>> work) throws InterruptedException, ExecutionException {

        final List<T> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(work.size())) {

            for (final Future<T> result: executor.invokeAll(work)) {

                results.add(result.get());
            }
        }
        return results;
    }

    static NewAccount newAccount(final String username, final String email) {

        return new NewAccount(username, email, AccountStatus.ACTIVE, PasswordHashing.withDefaults().encode(PASSWORD),
            Set.of(USER, ADMIN), null);
    }

    static StoredRefreshToken token(final UUID account, final UUID family, final String hash) {

        final Instant now = Instant.now();

        return new StoredRefreshToken(account, family, hash, now.plusSeconds(IDLE_SECONDS),
            now.plusSeconds(FAMILY_SECONDS), null, false);
    }

    static SecretKey signingKey() {

        return SIGNING_KEY;
    }

    static Services services(final Stores stores) {

        final AccountSettings settings = AccountSettings.defaults();
        final TokenIssuer issuer
            = new TokenIssuer(new NimbusJwtEncoder(new ImmutableSecret<>(SIGNING_KEY)), settings, Clock.systemUTC());
        final SessionGenerationCheck check = new SessionGenerationCheck(stores.directory(), stores.states(), settings);
        final RefreshFamilies families = new RefreshFamilies(stores.tokens(), stores.sessions(), stores.states(),
            stores.directory(), issuer, check, AccountEvents.NONE);
        final SignInService signIn = new SignInService(stores.directory(), stores.states(),
            PasswordHashing.withDefaults(), families, settings, Clock.systemUTC(), AccountEvents.NONE);

        return new Services(families, signIn);
    }

    private static SecretKey key() {

        final byte[] bytes = new byte[KEY_BYTES];
        new SecureRandom().nextBytes(bytes);

        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    /**
     * The core services wired over one stack.
     *
     * @param families the refresh families.
     * @param signIn   the sign-in service.
     */
    record Services(RefreshFamilies families, SignInService signIn) {}
}
