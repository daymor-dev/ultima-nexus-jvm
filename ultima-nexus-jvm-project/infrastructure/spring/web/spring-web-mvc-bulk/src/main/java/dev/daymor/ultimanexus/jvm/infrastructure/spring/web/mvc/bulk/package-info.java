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
 * Spring MVC controller interfaces for the body-driven bulk
 * write surface — the {@code POST}/{@code PUT}/{@code PATCH}/{@code DELETE}
 * endpoints rooted at the {@code ${ultima-nexus.bulk.path-segment}}
 * sub-path of the entity's collection (default
 * {@code /entities/bulk}).
 *
 * <p>
 * Each mixin is a {@code default}-method-only interface that a
 * generated {@code @RestController} implements; the endpoint
 * parses the request body envelope into a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest},
 * resolves the per-request
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferences}
 * from the {@code Prefer:} header and the bulk query parameters,
 * runs the relevant
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkSafetyValidator}
 * guard, hands off to the corresponding {@code InputAdapter*All}
 * for transformation and persistence, and lets the adapter's
 * output pipeline encode the {@code BulkResult} into the response.
 * Idempotency-key replay (the
 * {@code dev.daymor.ultimanexus.jvm.configuration.spring.bulk.BulkIdempotencyInterceptor}
 * lookup-and-store) is wired by the auto-configuration as a
 * cross-cutting interceptor so the controller mixins stay thin and
 * idempotency works uniformly for every bulk endpoint.
 * </p>
 *
 * <p>
 * Verb mapping is fixed:
 * {@code POST /entities/bulk} = {@code SAVE_ALL},
 * {@code PUT /entities/bulk} = {@code UPDATE_ALL},
 * {@code PATCH /entities/bulk} = {@code PATCH_ALL},
 * {@code DELETE /entities/bulk} = {@code DELETE_ALL_BY_ID}.
 * The collection-path filtered-write surface
 * ({@code PUT/PATCH/DELETE /entities?filter=…}) lives in the
 * {@code spring-web-mvc-filter} extension; the two camps coexist
 * structurally — the {@code /bulk} sub-path segment routes to
 * Camp A, the query string routes to Camp B, and the
 * {@code /{id}} segment continues to route to the single-row
 * controllers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.bulk;

import org.jspecify.annotations.NullMarked;
