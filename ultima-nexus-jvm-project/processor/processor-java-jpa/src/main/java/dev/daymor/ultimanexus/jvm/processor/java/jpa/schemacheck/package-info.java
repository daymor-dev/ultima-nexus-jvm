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
 * Checks, without a database, that a generated migration creates the schema
 * the generated JPA mapping expects.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.MappedSchemaReader}
 * reads the tables, columns, and sequences the generated entities expect;
 * {@link dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.MigrationScriptReader}
 * reads what the generated scripts create; and
 * {@link dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaConsistency}
 * compares the two the way the persistence provider's startup schema
 * validation does, reporting every mismatch at once where validation stops at
 * the first.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import org.jspecify.annotations.NullMarked;
