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

/**
 * Provides Spring Boot environment post-processing that points the
 * database-migration runner at the framework-generated migrations.
 *
 * <p>
 * This package contains
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.migration.MigrationLocationPostProcessor},
 * which defaults {@code spring.flyway.locations} and
 * {@code spring.liquibase.change-log} to the generated migration
 * location at lowest precedence so user-provided values always win. The
 * package is migration-provider-neutral: it sets both providers'
 * properties and references no Flyway or Liquibase type.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.migration;

import org.jspecify.annotations.NullMarked;
