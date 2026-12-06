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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link StartupBlocking}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StartupBlockingTest {

    /** The property holding the startup timeout. */
    private static final String TIMEOUT_KEY = "ultima-nexus.startup.timeout";

    /** The property holding the R2DBC URL. */
    private static final String URL_KEY = "spring.r2dbc.url";

    /** What is being initialised, as a message names it. */
    private static final String WHAT = "the background-job schema";

    /** The database as a message names it. */
    private static final String DATABASE = "r2dbc:postgresql://db.internal:5432/orders";

    /** A URL carrying credentials and a query. */
    private static final String URL = "r2dbc:postgresql://app:s3cret@db.internal:5432/orders?sslmode=require";

    /** A short timeout. */
    private static final Duration SHORT = Duration.ofMillis(300);

    /** The longest a never-completing wait may take to fail. */
    private static final Duration FAR_BELOW_A_HANG = Duration.ofSeconds(5);

    /** The default timeout. */
    private static final Duration DEFAULT = Duration.ofSeconds(60);

    /** An explicit timeout. */
    private static final Duration FIVE_SECONDS = Duration.ofSeconds(5);

    /** The cause's message. */
    private static final String REFUSED = "connection refused";

    /** A value the work completes with. */
    private static final int VALUE = 7;

    @Test
    void neverCompletingWorkFailsWithTheActionableMessage() {

        final StartupBlocking blocking = new StartupBlocking(SHORT, DATABASE);

        assertThatThrownBy(() -> blocking.await(WHAT, Mono.never())).isInstanceOf(StartupBlockingException.class)
            .hasMessageContaining(WHAT)
            .hasMessageContaining(DATABASE)
            .hasMessageContaining(TIMEOUT_KEY)
            .hasMessageContaining("300ms");
    }

    @Test
    void neverCompletingWorkFailsWithinTheTimeout() {

        final StartupBlocking blocking = new StartupBlocking(SHORT, DATABASE);
        final long started = System.nanoTime();

        assertThatThrownBy(() -> blocking.await(WHAT, Mono.never())).isInstanceOf(StartupBlockingException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(FAR_BELOW_A_HANG);
    }

    @Test
    void completedWorkReturnsItsValue() {

        assertThat(StartupBlocking.defaults().await(WHAT, Mono.just(VALUE))).isEqualTo(VALUE);
    }

    @Test
    void failedWorkIsReportedWithItsContextAndCause() {

        final IllegalStateException cause = new IllegalStateException(REFUSED);

        assertThatThrownBy(() -> StartupBlocking.defaults().await(WHAT, Mono.error(cause)))
            .isInstanceOf(StartupBlockingException.class)
            .hasMessageContaining(WHAT)
            .hasMessageContaining(REFUSED)
            .hasCause(cause);
    }

    @Test
    void theTimeoutDefaultsToSixtySeconds() {

        assertThat(StartupBlocking.from(new MockEnvironment()).timeout()).isEqualTo(DEFAULT);
    }

    @Test
    void theTimeoutIsReadFromTheProperty() {

        final MockEnvironment environment = new MockEnvironment().withProperty(TIMEOUT_KEY, "5s");

        assertThat(StartupBlocking.from(environment).timeout()).isEqualTo(FIVE_SECONDS);
    }

    @Test
    void theTargetNeverCarriesCredentialsOrQueryParameters() {

        final MockEnvironment environment = new MockEnvironment().withProperty(URL_KEY, URL);

        assertThat(StartupBlocking.from(environment).target()).isEqualTo(DATABASE);
    }

    @Test
    void anUnsetUrlIsDescribedByItsProperty() {

        assertThat(StartupBlocking.from(new MockEnvironment()).target()).contains(URL_KEY);
    }

    @Test
    void aNonPositiveTimeoutIsRejected() {

        assertThatThrownBy(() -> new StartupBlocking(Duration.ZERO, DATABASE))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
