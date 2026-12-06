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
 * Functional test interface for filtering an entity by a leaf reached
 * through one of its relationships ({@code @Filter(traversable = true)}).
 *
 * <p>
 * Covers both the one-hop singular traversal (for example
 * {@code GET /departments?companyName<Op>=}) and the
 * collection-element traversal (for example
 * {@code GET /companies?tagsLabel<Op>=}). The collection variant is
 * compiled to an {@code EXISTS} subquery so a matching owner appears
 * once regardless of how many of its elements match.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshiptraversal;

import org.jspecify.annotations.NullMarked;
