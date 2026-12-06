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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.util.Optional;

import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;
import dev.daymor.ultimanexus.jvm.infrastructure.schedule.lock.shedlock.ShedLockScheduleLockPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link ScheduleLockAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleLockAutoConfigTest {

    /** The property that disables the lock backend. */
    private static final String LOCK_DISABLED = "ultima-nexus.schedule.lock.enabled=false";

    /** The runner exercising the lock auto-configuration in isolation. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ScheduleLockAutoConfig.class));

    @Test
    void shouldContributeShedLockPortWhenLockProviderPresent() {

        runner.withUserConfiguration(LockProviderConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ScheduleLockPort.class)
                .getBean(ScheduleLockPort.class)
                .isInstanceOf(ShedLockScheduleLockPort.class));
    }

    @Test
    void shouldNotContributeShedLockPortWhenNoLockProviderPresent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(ScheduleLockPort.class));
    }

    @Test
    void shouldNotContributeShedLockPortWhenLockDisabled() {

        runner.withUserConfiguration(LockProviderConfig.class)
            .withPropertyValues(LOCK_DISABLED)
            .run(context -> assertThat(context).doesNotHaveBean(ScheduleLockPort.class));
    }

    @Test
    void shouldBackOffWhenCustomLockPortPresent() {

        runner.withUserConfiguration(LockProviderConfig.class, CustomLockPortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ScheduleLockPort.class)
                .getBean(ScheduleLockPort.class)
                .isNotInstanceOf(ShedLockScheduleLockPort.class));
    }

    /**
     * Supplies a mocked ShedLock provider so the auto-configuration sees a
     * provider bean on the context.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration
    static class LockProviderConfig {

        /**
         * Contributes a mocked lock provider.
         *
         * @return the mocked provider.
         */
        @Bean
        LockProvider lockProvider() {

            return mock(LockProvider.class);
        }
    }

    /**
     * Supplies a user-defined lock port so the auto-configuration backs off.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration
    static class CustomLockPortConfig {

        /**
         * Contributes a user-defined lock port.
         *
         * @return the custom port.
         */
        @Bean
        ScheduleLockPort customLockPort() {

            return definition -> Optional.empty();
        }
    }
}
