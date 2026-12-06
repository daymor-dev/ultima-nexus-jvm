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
 * Spring MVC controller interfaces for filtered read endpoints
 * ({@code GET}) and the predicate-driven filtered-write endpoints
 * ({@code PUT} / {@code PATCH} / {@code DELETE}) that live on the
 * collection path with a query-string predicate.
 *
 * <p>
 * Read side:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter.MvcControllerFindAllFiltered}
 * /
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter.MvcControllerCountFiltered}
 * /
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter.MvcControllerAggregateFiltered}.
 * Write side:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter.MvcControllerUpdateFiltered}
 * /
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter.MvcControllerPatchFiltered}
 * /
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter.MvcControllerDeleteFiltered}
 * — Camp B of the bulk-write surface (Camp A's envelope-bulk
 * controllers live at the {@code ${ultima-nexus.bulk.path-segment}}
 * sub-path in {@code spring-web-mvc-bulk}). The typed
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest}
 * record is bound from query parameters by Spring's implicit
 * {@code @ModelAttribute} data binding; the read-side page
 * request and order are bound by the framework's pagination
 * argument resolvers, and the write-side per-request
 * preferences ({@code Prefer:} header + {@code ?dryRun} /
 * {@code ?limit} / {@code ?order} / {@code ?confirmEmpty}) are
 * bound through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams}
 * +
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser}.
 * </p>
 *
 * <p>
 * The Camp B write-side mixins deliberately do not extend any
 * unfiltered-verb parent: inheriting two {@code default}
 * {@code @PutMapping} / {@code @PatchMapping} / {@code @DeleteMapping}
 * methods on the same path triggers Spring MVC's
 * {@code Ambiguous mapping} error at startup. The empty-filter
 * case is handled by the filtered endpoint itself through
 * {@code FilterRequest.empty()} and the {@code ?confirmEmpty=true}
 * escape hatch.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter;

import org.jspecify.annotations.NullMarked;
