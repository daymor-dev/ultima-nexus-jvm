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
 * Schema-documentation generation utilities for annotation processors.
 *
 * <p>
 * Processors in this framework accumulate the entities they generate
 * and emit human-readable schema documentation — Mermaid
 * entity-relationship diagrams ({@code .mmd}) and DBML ({@code .dbml})
 * — under {@code META-INF/schema-docs/} in the class output. The
 * opt-in {@code generateSchemaDocs} Gradle task collects these files
 * into a documentation directory for embedding in Antora pages or
 * uploading to dbdocs.io.
 * </p>
 *
 * <p>
 * The package is backend-neutral: it reads only the vendor-agnostic
 * {@code EntityMetadata} and never touches JPA, Hibernate, or Spring
 * types, in line with the {@code processor-java-common} layering
 * contract.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import org.jspecify.annotations.NullMarked;
