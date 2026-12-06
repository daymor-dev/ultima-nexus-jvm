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

package dev.daymor.ultimanexus.jvm.configuration.spring.migration;

/**
 * Thrown at start-up when a migration tool is present and enabled, but Spring Boot created nothing to run it.
 *
 * <p>
 * Spring Boot runs Flyway or Liquibase only when it has a JDBC connection for it: a {@code DataSource}, JDBC
 * connection details, or the tool's own URL property. An R2DBC application has no {@code DataSource} — Spring Boot
 * does not build one beside a {@code ConnectionFactory} — so without the tool's own URL it runs nothing, and the
 * application starts against a schema that was never created. Docker Compose and Testcontainers hide this by
 * supplying connection details of their own, which is why it first shows up in a deployment.
 * </p>
 *
 * {@snippet :
 * throw new MigrationRunnerNotConfiguredException(MigrationProvider.FLYWAY);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class MigrationRunnerNotConfiguredException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /** The tool that would not run. */
    private final MigrationProvider provider;

    /**
     * Creates the exception for one tool.
     *
     * @param provider the tool that is present and enabled but has nothing to run it.
     */
    public MigrationRunnerNotConfiguredException(final MigrationProvider provider) {

        super(provider.getDisplayName()
            + " is on the classpath and enabled, but has no database connection, so the "
            + "application's migrations would not run.");
        this.provider = provider;
    }

    /**
     * The tool that would not run.
     *
     * @return the migration tool.
     */
    public MigrationProvider getProvider() {

        return provider;
    }
}
