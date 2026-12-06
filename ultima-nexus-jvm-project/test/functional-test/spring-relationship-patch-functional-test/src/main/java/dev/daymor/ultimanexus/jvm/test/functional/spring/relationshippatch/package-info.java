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
 * Functional test interface for the wholesale-replace PATCH a
 * {@code @Relationship(patchable = true)} collection exposes on the
 * owner's single-resource {@code PATCH} endpoint.
 *
 * <p>
 * Drives the RFC 6902 JSON Patch ({@code replace} / {@code remove} on
 * the relationship pointer) and RFC 7396 JSON Merge Patch
 * ({@code {"<rel>": [...]}} / explicit {@code null}) wire formats over
 * HTTP and asserts the persisted collection plus the documented
 * rejection and rollback contracts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshippatch;

import org.jspecify.annotations.NullMarked;
