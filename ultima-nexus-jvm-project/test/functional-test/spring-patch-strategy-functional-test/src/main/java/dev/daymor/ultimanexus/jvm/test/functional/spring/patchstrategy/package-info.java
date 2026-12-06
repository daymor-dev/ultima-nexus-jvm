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
 * Functional test interfaces for the PATCH wire-format operation
 * matrix.
 *
 * <p>
 * Provides {@link FTPatchScalarJsonPatchTest} and {@link FTPatchScalarMergePatchTest} — the RFC 6902 JSON Patch and
 * RFC 7396 JSON Merge Patch operation matrix exercised over HTTP
 * against a seeded entity and verified through {@code GET /{id}}: a
 * scalar {@code replace}/{@code remove}, an enum {@code replace} with
 * string coercion, and an embeddable sub-path / whole-object
 * {@code replace}. The concrete generated suite supplies the per-shape
 * pointers, values, and JSON-path read assertions resolved from the
 * entity metadata.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.patchstrategy;

import org.jspecify.annotations.NullMarked;
