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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.resilience;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving a saturated policy actually sheds
 * load rather than queueing without bound.
 *
 * <p>
 * The whole point of the feature is that a bound configured in
 * properties changes how a running application behaves under load, so
 * this boots the app with the {@code checkout} bound closed to a single
 * concurrent call and no wait for a slot, then drives more callers at
 * the bounded surface than it can admit. Every shed response is asserted
 * to carry {@code Retry-After}, which is what makes the refusal
 * actionable rather than merely an error.
 * </p>
 *
 * <p>
 * The unbounded {@code Ledger} surface is asserted in the same run. That
 * is what makes a {@code 503} attributable to the policy rather than to
 * an application that has exhausted its threads — the failure mode a
 * green shed assertion would otherwise hide.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
@TestPropertySource(properties = {
    "ultima-nexus.resilience.policy.checkout.max-concurrent=1",
    "ultima-nexus.resilience.policy.checkout.acquire-timeout=0s", "ultima-nexus.security.filter-chain.enabled=false"
})
class ReservationResilienceFT {

    /** The base path the bounded entity is exposed at. */
    private static final String BOUNDED_PATH = "/api/reservations";

    /** The base path the unbounded entity is exposed at. */
    private static final String OPEN_PATH = "/api/ledgers";

    /** The status a shed call answers with. */
    private static final int SERVICE_UNAVAILABLE = 503;

    /** The status an admitted call answers with. */
    private static final int OK = 200;

    /** The header a shed call must carry so the caller can back off. */
    private static final String RETRY_AFTER = "Retry-After";

    /** How many callers race for the single permit. */
    private static final int CONTENDERS = 12;

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldShedAtLeastOneCallerWhenTheBoundIsSaturated() {

        assertThat(raceForThePermit()).extracting(Attempt::status).contains(SERVICE_UNAVAILABLE);
    }

    @Test
    void shouldAdmitAtLeastOneCallerWhileShedding() {

        assertThat(raceForThePermit()).extracting(Attempt::status).contains(OK);
    }

    @Test
    void shouldCarryRetryAfterOnEveryShedResponse() {

        final List<Attempt> shed
            = raceForThePermit().stream().filter(attempt -> attempt.status() == SERVICE_UNAVAILABLE).toList();

        assertThat(shed).isNotEmpty().allSatisfy(attempt -> assertThat(attempt.retryAfter()).isNotNull());
    }

    @Test
    void shouldKeepServingTheUnboundedSurfaceWhileTheOtherSheds() {

        raceForThePermit();

        assertThat(attempt(OPEN_PATH).status()).isEqualTo(OK);
    }

    @Test
    void shouldAdmitAnUncontendedCallOnTheBoundedSurface() {

        assertThat(attempt(BOUNDED_PATH).status()).isEqualTo(OK);
    }

    private List<Attempt> raceForThePermit() {

        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {

            final Callable<Attempt> call = () -> attempt(BOUNDED_PATH);
            final List<Future<Attempt>> pending = pool.invokeAll(Collections.nCopies(CONTENDERS, call));

            return pending.stream().map(ReservationResilienceFT::valueOf).toList();
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while racing for the permit", e);
        }
    }

    private Attempt attempt(final String path) {

        final EntityExchangeResult<String> result = client.get().uri(path).exchange().returnResult(String.class);

        return new Attempt(result.getStatus().value(), result.getResponseHeaders().getFirst(RETRY_AFTER));
    }

    private static <T> T valueOf(final Future<T> future) {

        try {

            return future.get();
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while collecting a racing call", e);
        } catch (final ExecutionException e) {

            throw new IllegalStateException("A racing call failed", e);
        }
    }

    /**
     * One call's outcome: the status it received and the back-off hint
     * that came with it.
     *
     * @param status     the HTTP status the call answered with.
     * @param retryAfter the {@code Retry-After} value, absent unless shed.
     */
    private record Attempt(int status, @Nullable String retryAfter) {

        // Carries just enough of the response to assert shed behaviour
    }
}
