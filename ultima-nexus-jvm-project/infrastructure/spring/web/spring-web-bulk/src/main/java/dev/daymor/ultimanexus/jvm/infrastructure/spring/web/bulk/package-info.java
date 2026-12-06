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
 * Web-layer cross-cutting utilities shared by the body-driven
 * ({@code /entities/bulk}) and predicate-driven
 * ({@code /entities?filter=…}) bulk-write controllers.
 *
 * <p>
 * This package owns the wire-format concerns the adapter and
 * service layers deliberately stay out of:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties}
 * — the resolved {@code ultima-nexus.bulk.*} configuration,
 * exposing {@code toBulkLimits()} so the service layer receives a
 * single immutable {@code BulkLimits}.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestParser}
 * — normalises the deserialized {@code {"items":[…]}} /
 * {@code {"ids":[…]}} envelope fields into a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest}
 * (PATCH-document parsing stays with the {@code PatchPayloadParser}
 * façade in {@code spring-web-patch}).</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkResponseEncoder}
 * — turns a {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * into the body-driven {@code 207}/{@code 200} envelope or the
 * filtered {@code {affectedRows, outcomes:[]}} shape.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser}
 * — parses the per-request {@code Prefer:} directives and the
 * {@code ?dryRun} / {@code ?limit} / {@code ?order} /
 * {@code ?confirmEmpty} query parameters into a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferences}.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkSafetyValidator}
 * — enforces {@code BulkLimits}, the {@code ?limit}-requires-{@code ?order}
 * rule, and the {@code confirmEmpty} escape hatch, failing with an
 * exception the framework's exception handler renders as
 * {@code application/problem+json}.</li>
 * </ul>
 *
 * <p>
 * Replay-detection for the {@code Idempotency-Key} request header is
 * shared with the single-resource write path through the framework's
 * {@code IdempotencyStore} SPI (in
 * {@code infrastructure.spring.web.mvc.idempotency}); the bulk filter
 * stores a batch response under the key with a {@code null} body hash
 * so any retry of the same key replays verbatim. The backend
 * (in-memory, Redis, or database) is selected once, framework-wide,
 * via {@code ultima-nexus.idempotency.store}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import org.jspecify.annotations.NullMarked;
