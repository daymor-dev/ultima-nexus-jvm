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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureFlagStoreAutoConfigTest {

    /** A fixture of the test. */
    private static final String FLAG = "new-checkout";

    /** A fixture of the test. */
    private static final String ENABLED = "ultima-nexus.feature-flags.flags." + FLAG + ".enabled=true";

    /** A fixture of the test. */
    private static final String JDBC = "ultima-nexus.feature-flags.store.type=jdbc";

    /** A fixture of the test. */
    private static final String REFRESH = "ultima-nexus.feature-flags.store.refresh=PT0.05S";

    /** A fixture of the test. */
    private static final long POLL_MILLIS = 20L;

    /** A fixture of the test. */
    private static final long WAIT_MILLIS = 5_000L;

    /** A fixture of the test. */
    private final Map<String, Boolean> persisted = new HashMap<>();

    /** A fixture of the test. */
    private final FlagStore store = new FlagAdminControllerTest.MapStore(persisted);

    /** The runner the auto-configuration is exercised through. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(FeatureFlagStoreAutoConfig.class, FeatureFlagAutoConfig.class))
        .withBean(FlagStore.class, () -> store);

    @Test
    void shouldStayReadOnlyWhenNoStoreIsConfigured() {

        runner.withPropertyValues(ENABLED).run(context -> {

            assertThat(context).doesNotHaveBean(FlagOverrides.class);
            assertThat(context.getBean(FeatureFlagPort.class).isEnabled(FLAG, FlagContext.EMPTY)).isTrue();
        });
    }

    @Test
    void shouldApplyStoredOverrideOverTheConfiguredRuleWhenStoreIsConfigured() {

        persisted.put(FLAG, false);

        runner.withPropertyValues(ENABLED, JDBC, REFRESH).run(context -> {

            final FeatureFlagPort port = context.getBean(FeatureFlagPort.class);

            awaitDecision(port, false);
        });
    }

    @Test
    void shouldPickUpAnotherInstancesWriteOnTheNextReload() {

        runner.withPropertyValues(ENABLED, JDBC, REFRESH).run(context -> {

            final FeatureFlagPort port = context.getBean(FeatureFlagPort.class);
            assertThat(port.isEnabled(FLAG, FlagContext.EMPTY)).isTrue();

            persisted.put(FLAG, false);

            awaitDecision(port, false);
        });
    }

    private static void awaitDecision(final FeatureFlagPort port, final boolean expected) throws InterruptedException {

        final long until = System.nanoTime() + Duration.ofMillis(WAIT_MILLIS).toNanos();

        while (System.nanoTime() < until && port.isEnabled(FLAG, FlagContext.EMPTY) != expected) {

            Thread.sleep(POLL_MILLIS);
        }
        assertThat(port.isEnabled(FLAG, FlagContext.EMPTY)).isEqualTo(expected);
    }
}
