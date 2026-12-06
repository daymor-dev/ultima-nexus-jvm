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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.sql.init.dependency.AbstractBeansOfTypeDatabaseInitializerDetector;
import org.springframework.boot.sql.init.dependency.DatabaseInitializationDependencyConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * A migration tool that takes its time, for tests of the order a context starts in.
 *
 * <p>
 * {@link Migration} is detected as a database initializer, the way Flyway is, so every bean that uses the database
 * must wait for it. {@link Config} registers it after the store configuration, as an application's migration tool can
 * be, so without the ordering under test the store beans would be created first.
 * </p>
 *
 * {@snippet :
 *
 * AutoConfigurations.of(FeatureFlagStoreAutoConfig.class, SlowMigrationFixture.Config.class);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SlowMigrationFixture {

    /** How long the migration lasts. */
    static final Duration DURATION = Duration.ofMillis(400);

    private SlowMigrationFixture() {

        // Not instantiable
    }

    /**
     * Tells whether the migration has finished, so a store standing in for the database can refuse to answer, as a
     * missing table does, until it has.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Progress {

        /** Whether the migration has finished. */
        private final AtomicBoolean done = new AtomicBoolean();

        /**
         * Whether the migration has finished.
         *
         * @return {@code true} once it has.
         */
        boolean finished() {

            return done.get();
        }
    }

    /**
     * A database initializer that sleeps, then reports that it has finished.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Migration implements InitializingBean {

        /** Receives the end of the migration. */
        private final Progress progress;

        Migration(final Progress progress) {

            this.progress = progress;
        }

        @Override
        public void afterPropertiesSet() {

            try {

                Thread.sleep(DURATION);
            } catch (final InterruptedException interrupted) {

                Thread.currentThread().interrupt();
                throw new IllegalStateException("The migration was interrupted", interrupted);
            }
            progress.done.set(true);
        }
    }

    /**
     * Makes the context treat a {@link Migration} as a database initializer.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Detector extends AbstractBeansOfTypeDatabaseInitializerDetector {

        @Override
        protected Set<Class<?>> getDatabaseInitializerBeanTypes() {

            return Set.of(Migration.class);
        }
    }

    /**
     * Registers the migration after the flag store configuration.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration(after = FeatureFlagStoreAutoConfig.class)
    @Import(DatabaseInitializationDependencyConfigurer.class)
    public static class Config {

        /**
         * Registers the migration.
         *
         * @param  progress receives the end of the migration.
         * @return          the migration.
         */
        @Bean
        Migration slowMigration(final Progress progress) {

            return new Migration(progress);
        }
    }
}
