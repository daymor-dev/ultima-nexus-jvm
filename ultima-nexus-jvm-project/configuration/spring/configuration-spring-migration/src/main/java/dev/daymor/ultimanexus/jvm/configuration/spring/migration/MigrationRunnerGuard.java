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

import java.util.List;

import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.Environment;
import org.springframework.util.ClassUtils;

/**
 * Refuses to let an application start when its migrations would silently not run.
 *
 * <p>
 * Checked once every bean exists and before the web server starts, so an application with a migration tool
 * present and enabled but no bean running it stops with {@link MigrationRunnerNotConfiguredException} instead of
 * serving requests against a schema that was never created. An application that runs its migrations elsewhere
 * says so with the tool's own {@code enabled} property.
 * </p>
 *
 * {@snippet :
 * // Registered by MigrationRunnerGuardAutoConfig; an R2DBC application then names the migration connection:
 * // spring.flyway.url=jdbc:postgresql://db:5432/app
 * // spring.flyway.user=app
 * // spring.flyway.password=${DB_PASSWORD}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationRunnerGuard implements SmartInitializingSingleton {

    /** Where the runner beans are looked for. */
    private final ListableBeanFactory beanFactory;

    /** Where the tools' {@code enabled} properties are read. */
    private final Environment environment;

    /** The class loader the tools are looked for on. */
    private final ClassLoader classLoader;

    /** The tools checked. */
    private final List<MigrationProvider> providers;

    /**
     * Creates the guard.
     *
     * @param beanFactory the application's bean factory.
     * @param environment the application's environment.
     * @param classLoader the class loader the migration tools are resolved against.
     */
    public MigrationRunnerGuard(
        final ListableBeanFactory beanFactory, final Environment environment, final ClassLoader classLoader) {

        this.beanFactory = beanFactory;
        this.environment = environment;
        this.classLoader = classLoader;
        this.providers = List.of(MigrationProvider.values());
    }

    @Override
    public void afterSingletonsInstantiated() {

        for (final MigrationProvider provider: providers) {

            if (expectedToRun(provider) && !hasRunner(provider)) {

                throw new MigrationRunnerNotConfiguredException(provider);
            }
        }
    }

    private boolean expectedToRun(final MigrationProvider provider) {

        return ClassUtils.isPresent(provider.getRunnerClass(), classLoader)
            && environment.getProperty(provider.getEnabledProperty(), Boolean.class, Boolean.TRUE);
    }

    private boolean hasRunner(final MigrationProvider provider) {

        return beanFactory.getBeanNamesForType(ClassUtils.resolveClassName(provider.getRunnerClass(), classLoader),
            true, false).length > 0;
    }
}
