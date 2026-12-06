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
 * Javadoc extraction utilities shared across Ultima Nexus
 * annotation processors.
 *
 * <p>
 * {@link JavadocExtractor} reads the Javadoc on a user-written
 * record or method and returns a structured
 * {@link JavadocBlock}. Generators consume the block to emit
 * documentation-aware artefacts (OpenAPI schemas, test class
 * Javadoc, log message hints) without ever asking the user to
 * duplicate text already present in their domain source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.javadoc;

import org.jspecify.annotations.NullMarked;
