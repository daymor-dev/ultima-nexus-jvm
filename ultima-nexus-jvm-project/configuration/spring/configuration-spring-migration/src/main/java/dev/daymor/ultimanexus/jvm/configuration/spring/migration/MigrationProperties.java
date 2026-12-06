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

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The migration configuration of an application under the {@code ultima-nexus.migration} prefix.
 *
 * <p>
 * Flyway and Liquibase can share one schema, but Flyway refuses a schema that Liquibase already wrote to
 * unless it baselines that schema. The {@code baseline-*} keys state that choice once; the Liquibase keys
 * switch it and name its change log. {@link MigrationWrapperPostProcessor} translates each key into the
 * native {@code spring.flyway.*} or {@code spring.liquibase.*} setting. The native keys keep working and
 * win where an application sets both. A key left unset contributes nothing.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.migration.baseline-on-migrate = true
 * ultima-nexus.migration.baseline-version = 0
 * ultima-nexus.migration.liquibase.enabled = true
 * }
 *
 * @param  baselineOnMigrate whether Flyway baselines a non-empty schema that has no history table;
 *                           translates into {@code spring.flyway.baseline-on-migrate}.
 * @param  baselineVersion   the version Flyway gives the baseline; translates into
 *                           {@code spring.flyway.baseline-version}.
 * @param  liquibase         the Liquibase switches.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
@ConfigurationProperties(prefix = MigrationProperties.PREFIX)
public record MigrationProperties(
    @Nullable Boolean baselineOnMigrate, @Nullable String baselineVersion, @DefaultValue Liquibase liquibase) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.migration";

    /**
     * The Liquibase switches, bound under {@code ultima-nexus.migration.liquibase.*}.
     *
     * @param  enabled   whether Liquibase runs; translates into {@code spring.liquibase.enabled}.
     * @param  changeLog the master change log; translates into {@code spring.liquibase.change-log}.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Liquibase(@Nullable Boolean enabled, @Nullable String changeLog) {}
}
