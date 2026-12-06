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
 * Vendor-neutral primitives for emitting typed query records and
 * resolving queryable properties from {@code @Queryable} entities.
 *
 * <p>
 * This package houses the codegen logic that produces the typed
 * {@code {Entity}FilterRequest} record contract — the part of the
 * filtering feature that is independent of any HTTP framework
 * (Spring), persistence backend (JPA, Hibernate), or doc tool
 * (springdoc). A future non-Spring backend (Quarkus, Micronaut,
 * GraphQL input types, CLI flags) can consume the same primitives
 * by supplying a custom {@link ComponentNamingPolicy}.
 * </p>
 *
 * <p>
 * Pluggable surfaces:
 * </p>
 * <ul>
 * <li>{@link ComponentNamingPolicy} — controls the wire-name of
 * each typed-record component. The default
 * {@link CamelCaseComponentNamingPolicy} follows the OData /
 * Microsoft Graph convention ({@code companyNameStartsWith}).
 * Other backends supply their own (kebab-case CLI flags, GraphQL
 * naming, JSON-RPC).</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.querying;

import org.jspecify.annotations.NullMarked;
