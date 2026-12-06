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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

import java.time.Duration;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.assertj.AssertableWebApplicationContext;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests what the account module refuses at start-up on a servlet application, naming the missing piece or the
 * setting: a request thread must never wait without a bound.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountServletStartupTest {

    /** The setting that bounds a wait. */
    private static final String CALL_TIMEOUT = AccountFixtures.ACCOUNT + "web.call-timeout";

    /** The wait the module allows a request when told nothing. */
    private static final Duration DEFAULT_BOUND = Duration.ofSeconds(30);

    /** The runner over the module. */
    private final WebApplicationContextRunner runner = ServletAccountFixtures.runner();

    private void withInfrastructure(final String[] properties, final Consumer<AssertableWebApplicationContext> check) {

        runner.withUserConfiguration(ServletAccountFixtures.Infrastructure.class)
            .withPropertyValues(properties)
            .run(check::accept);
    }

    @Test
    void shouldBoundTheWaitOfRequestAtThirtySecondsUnlessTold() {

        withInfrastructure(new String[0],
            context -> assertThat(context.getBean(AccountProperties.class).web().callTimeout())
                .isEqualTo(DEFAULT_BOUND));
    }

    @Test
    void shouldTakeTheBoundFromTheSetting() {

        withInfrastructure(new String[] {
            CALL_TIMEOUT + "=2s"
        }, context -> assertThat(context.getBean(AccountProperties.class).web().callTimeout())
            .isEqualTo(Duration.ofSeconds(2)));
    }

    @Test
    void shouldRefuseToStartWithBoundThatIsNotPositiveNamingTheSetting() {

        withInfrastructure(new String[] {
            CALL_TIMEOUT + "=0s"
        }, context -> assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining(CALL_TIMEOUT));
    }

    @Test
    void shouldFailNamingTheMailTransportWhenNoPortExists() {

        runner.withUserConfiguration(ServletAccountFixtures.NoMail.class)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("NotificationPort"));
    }

    @Test
    void shouldFailNamingTheDatabaseClientWhenThereIsNone() {

        runner.withUserConfiguration(ServletAccountFixtures.NoDatabase.class)
            .run(
                context -> assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("JdbcClient"));
    }
}
