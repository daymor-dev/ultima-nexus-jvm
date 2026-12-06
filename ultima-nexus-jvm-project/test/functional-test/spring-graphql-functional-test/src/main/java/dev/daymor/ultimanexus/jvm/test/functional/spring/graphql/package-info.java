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
 * Functional-test support for a generated GraphQL surface.
 *
 * <p>
 * The assertions live here rather than in the generator so that a
 * generated suite stays a handful of accessors: what a GraphQL surface
 * must satisfy is the same for every entity, and keeping it hand-written
 * means it is itself reviewable and testable.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.graphql;

import org.jspecify.annotations.NullMarked;
