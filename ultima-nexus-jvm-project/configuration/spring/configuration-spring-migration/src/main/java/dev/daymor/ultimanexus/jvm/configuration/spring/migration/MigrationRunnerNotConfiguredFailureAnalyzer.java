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

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Explains a {@link MigrationRunnerNotConfiguredException} in terms of what to set.
 *
 * {@snippet :
 * // Registered in META-INF/spring.factories; Spring Boot prints its analysis when start-up fails:
 * // Action: Set spring.flyway.url, spring.flyway.user and spring.flyway.password ...
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationRunnerNotConfiguredFailureAnalyzer
    extends AbstractFailureAnalyzer<MigrationRunnerNotConfiguredException> {

    @Override
    protected FailureAnalysis analyze(final Throwable rootFailure, final MigrationRunnerNotConfiguredException cause) {

        final MigrationProvider provider = cause.getProvider();
        final String prefix = provider.getPropertyPrefix();

        return new FailureAnalysis(
            cause.getMessage()
                + " Spring Boot runs "
                + provider.getDisplayName()
                + " only when it has a JDBC connection for it, and an R2DBC application has no DataSource.",
            "Set "
                + prefix
                + ".url, "
                + prefix
                + ".user and "
                + prefix
                + ".password to the database the application "
                + "uses, or set "
                + provider.getEnabledProperty()
                + "=false if its migrations are applied some other way.",
            cause);
    }
}
