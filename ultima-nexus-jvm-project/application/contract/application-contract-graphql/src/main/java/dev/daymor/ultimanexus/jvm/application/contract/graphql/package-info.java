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
 * Vendor-neutral GraphQL contracts shared by every GraphQL surface the
 * framework generates.
 *
 * <p>
 * Nothing here depends on a GraphQL engine or on Spring: the types
 * describe what a GraphQL surface <em>means</em> — how a failure is
 * classified, what a cursor-paginated result looks like, and which
 * fields a caller selected — so that the same semantics can be served by
 * a blocking resolver, a reactive one, or a future non-Spring binding
 * without redefining the contract.
 * </p>
 *
 * <p>
 * The pagination shape follows the GraphQL cursor-connection convention
 * ({@code Connection} / {@code Edge} / {@code PageInfo}) because it is
 * what GraphQL clients expect, but it is expressed over the framework's
 * own cursor primitives rather than a vendor's.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.graphql;

import org.jspecify.annotations.NullMarked;
