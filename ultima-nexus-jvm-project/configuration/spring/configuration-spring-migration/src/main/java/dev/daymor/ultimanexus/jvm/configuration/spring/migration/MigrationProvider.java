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
 * A migration tool whose generated scripts the framework expects to run at start-up.
 *
 * <p>
 * Named by class rather than referenced, so this module compiles without either tool: an application carries
 * one of them, or neither.
 * </p>
 *
 * {@snippet :
 *
 * boolean present = ClassUtils.isPresent(MigrationProvider.FLYWAY.getRunnerClass(), classLoader);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum MigrationProvider {

    /** Flyway, run by Spring Boot's {@code Flyway} bean. */
    FLYWAY("Flyway", "org.flywaydb.core.Flyway", "spring.flyway"),

    /** Liquibase, run by Spring Boot's {@code SpringLiquibase} bean. */
    LIQUIBASE("Liquibase", "liquibase.integration.spring.SpringLiquibase", "spring.liquibase");

    /** The tool's name, as a reader knows it. */
    private final String displayName;

    /** The class of the bean Spring Boot runs the migrations with. */
    private final String runnerClass;

    /** The prefix of the tool's Spring Boot properties. */
    private final String propertyPrefix;

    MigrationProvider(final String displayName, final String runnerClass, final String propertyPrefix) {

        this.displayName = displayName;
        this.runnerClass = runnerClass;
        this.propertyPrefix = propertyPrefix;
    }

    /**
     * The tool's name, as a reader knows it.
     *
     * @return the display name, such as {@code Flyway}.
     */
    public String getDisplayName() {

        return displayName;
    }

    /**
     * The class of the bean Spring Boot runs the migrations with.
     *
     * @return the fully qualified class name.
     */
    public String getRunnerClass() {

        return runnerClass;
    }

    /**
     * The property that switches the tool off, {@code true} unless set.
     *
     * @return the property name, such as {@code spring.flyway.enabled}.
     */
    public String getEnabledProperty() {

        return propertyPrefix + ".enabled";
    }

    /**
     * The prefix of the properties that give the tool its own JDBC connection.
     *
     * @return the prefix, such as {@code spring.flyway}.
     */
    public String getPropertyPrefix() {

        return propertyPrefix;
    }
}
