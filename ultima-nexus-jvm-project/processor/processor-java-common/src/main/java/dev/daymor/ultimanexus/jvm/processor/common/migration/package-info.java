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
 * Schema-migration generation utilities for annotation processors.
 *
 * <p>
 * Processors accumulate the relational entities they generate and emit
 * database migrations from the same annotations that are the single
 * source of truth. The migration shape is rendered to the format the
 * selected provider expects: versioned SQL scripts for Flyway, or a
 * changelog for Liquibase. A second code generator (jOOQ) and the
 * application runtime both consume the generated files, so the
 * annotated model drives schema, query metamodel, and runtime
 * migration alike.
 * </p>
 *
 * <p>
 * The package is backend-neutral: it reads only the vendor-agnostic
 * {@code SchemaModel} / {@code EntityMetadata} and renders to plain
 * strings, never touching Flyway, Liquibase, jOOQ, JPA, or Spring
 * types, in line with the {@code processor-java-common} layering
 * contract. {@link dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationProvider}
 * is the framework's own enum, not a vendor type.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.migration;

import org.jspecify.annotations.NullMarked;
