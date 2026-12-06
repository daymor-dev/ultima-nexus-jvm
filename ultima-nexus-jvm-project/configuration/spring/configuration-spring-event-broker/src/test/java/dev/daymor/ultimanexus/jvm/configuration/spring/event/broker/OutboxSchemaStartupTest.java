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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.broker;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxSchemaInitializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

/**
 * Proves when the outbox backend creates its table: not at all when {@code initialize-schema} is off, and otherwise
 * only after a slow migration that is registered after the backend configuration has finished.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutboxSchemaStartupTest {

    /** Selects the outbox backend. */
    private static final String OUTBOX = "ultima-nexus.events.backend=outbox";

    /** Turns the start-up creation of the table off. */
    private static final String NO_SCHEMA = "ultima-nexus.events.outbox.initialize-schema=false";

    /** Context runner loading the outbox backend over a stub serializer. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(EventBackendAutoConfig.class))
            .withUserConfiguration(SerializerConfig.class)
            .withPropertyValues(OUTBOX);

    @Test
    void shouldCreateTheTableByDefault() {

        runner.withBean(DataSource.class, () -> mock(DataSource.class, RETURNS_DEEP_STUBS))
            .run(context -> assertThat(context).hasSingleBean(OutboxSchemaInitializer.class));
    }

    @Test
    void shouldNotCreateTheTableWhenSchemaInitializationIsOff() {

        runner.withBean(DataSource.class, () -> mock(DataSource.class, RETURNS_DEEP_STUBS))
            .withPropertyValues(NO_SCHEMA)
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(OutboxSchemaInitializer.class));
    }

    @Test
    void shouldCreateTheTableOnlyAfterTheMigration() throws SQLException {

        final SlowMigrationFixture.Progress progress = new SlowMigrationFixture.Progress();
        final AtomicBoolean firstUseAfterMigration = new AtomicBoolean();
        final AtomicBoolean used = new AtomicBoolean();
        final DataSource dataSource = mock(DataSource.class);
        willAnswer(call -> {

            if (used.compareAndSet(false, true)) {

                firstUseAfterMigration.set(progress.finished());
            }
            return mock(Connection.class, RETURNS_DEEP_STUBS);
        }).given(dataSource).getConnection();

        runner.withConfiguration(AutoConfigurations.of(SlowMigrationFixture.Config.class))
            .withBean(SlowMigrationFixture.Progress.class, () -> progress)
            .withBean(DataSource.class, () -> dataSource)
            .run(context -> {

                assertThat(context).hasNotFailed().hasSingleBean(OutboxSchemaInitializer.class);
                assertThat(used).as("the table was created").isTrue();
                assertThat(firstUseAfterMigration).as("the database was first used after the migration").isTrue();
            });
    }

    /**
     * Supplies the serializer the event mapper is wired against.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class SerializerConfig {

        /**
         * A serializer that writes nothing.
         *
         * @return the serializer.
         */
        @Bean
        BaseSerializer<String> serializer() {

            return new BaseSerializer<>() {

                @Override
                public String serialize(final @Nullable Object object) {

                    return "";
                }

                @Override
                public <T> @Nullable T deserialize(final String data, final Class<T> type) {

                    return null;
                }
            };
        }
    }
}
