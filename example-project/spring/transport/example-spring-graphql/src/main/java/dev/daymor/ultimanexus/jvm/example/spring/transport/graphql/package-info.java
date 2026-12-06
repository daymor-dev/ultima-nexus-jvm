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
 * Focused annotation-driven example demonstrating the GraphQL transport.
 *
 * <p>
 * A single {@code @ExposeGraphQl} declaration generates the schema, the queries and mutations, and — alongside
 * {@code @Events} — a change subscription, all driving the same use-case core the REST transport would. Adding
 * {@code @Secured} guards each of those fields with the entity's roles, as REST and gRPC guard their operations.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.transport.graphql;

import org.jspecify.annotations.NullMarked;
