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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A context whose migration is deliberately slow and registered after the scheduling configuration: whatever
 * registers a schedule (a generated {@code @Schedule} or {@code @Expires} registrar takes the port) must find the
 * migration finished, because a schedule may fire the moment it is registered.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleStartupOrderTest {

    @Test
    void shouldCreateTheSchedulingPortOnlyAfterTheMigration() {

        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ScheduleAutoConfig.class, SlowMigrationFixture.Config.class))
            .withBean(SlowMigrationFixture.Progress.class)
            .withBean(Registrar.class)
            .run(context -> {

                assertThat(context).hasNotFailed();
                assertThat(context.getBean(Registrar.class).migrationFinished())
                    .as("the migration had finished when the schedules were registered")
                    .isTrue();
            });
    }

    /**
     * Stands in for a generated registrar: it takes the port, as one does, and notes whether the migration had
     * finished by then.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Registrar {

        /** Whether the migration had finished when the port was handed over. */
        private final boolean finishedAtRegistration;

        Registrar(final ScheduledTaskPort port, final SlowMigrationFixture.Progress progress) {

            Objects.requireNonNull(port, "port");
            this.finishedAtRegistration = progress.finished();
        }

        boolean migrationFinished() {

            return finishedAtRegistration;
        }
    }
}
