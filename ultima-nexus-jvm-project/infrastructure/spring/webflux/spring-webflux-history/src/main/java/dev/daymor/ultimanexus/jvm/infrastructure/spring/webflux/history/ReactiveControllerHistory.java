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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.history;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRevisionView;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring WebFlux controller interface serving an entity's audit
 * trail without blocking the event loop.
 *
 * <p>
 * The reactive peer of {@code MvcControllerHistory}. Implement it in a
 * reactive {@code @RestController} to expose {@code GET /{id}/history} — the
 * entity's recorded revisions, newest first and paginated — and
 * {@code GET /{id}/history/{revision}} for a single past revision. Both
 * read through the neutral {@link ReactiveHistoryPort}, whose
 * {@code Flow.Publisher} results are bridged to Reactor here, so the same
 * controller serves an R2DBC store without a blocking database call.
 * </p>
 *
 * <p>
 * The port resolved here is the disclosing one, so a field the caller may
 * not see is masked or omitted in a revision exactly as it is on the entity
 * itself — the audit trail cannot be used to read around a field
 * restriction. The trail is scoped to the caller's tenant through
 * {@link #tenantContext()}, and path-level authorization is enforced ahead
 * of the handler by the framework's reactive security filter chain, as for
 * the entity's other reads.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/orders")
 * public class OrderHistoryController implements ReactiveControllerHistory {
 *
 *     @Override
 *     public ReactiveHistoryPort getReactiveHistoryPort() {
 *
 *         return historyPort;
 *     }
 *
 *     @Override
 *     public String historyEntityType() {
 *
 *         return "Order";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveHistoryPort
 * @see    HistoryRevisionView
 * @since  0.9.0
 */
public interface ReactiveControllerHistory {

    /** The default number of revisions a trail page carries. */
    String DEFAULT_PAGE_SIZE = "20";

    /** The default page read when the caller names none, matching the framework's 1-indexed pages. */
    String FIRST_PAGE = "1";

    /**
     * Returns the reactive port the trail is read through.
     *
     * @return the reactive history port.
     */
    ReactiveHistoryPort getReactiveHistoryPort();

    /**
     * Returns the simple name of the entity whose trail this controller
     * serves.
     *
     * @return the entity simple name.
     */
    String historyEntityType();

    /**
     * Returns the current-tenant seam scoping the trail, or {@code null} in
     * a single-tenant application.
     *
     * @return the tenant context, or {@code null}.
     */
    @Nullable
    default TenantContext tenantContext() {

        return null;
    }

    /**
     * Completes when the caller may read the entity's trail, and errors with the entity's own not-found
     * exception when they may not.
     *
     * <p>
     * The trail is keyed by identifier alone, so a controller serving an entity whose rows belong to a subject
     * overrides this to read the row through the entity's own by-identifier read with the caller's scope,
     * which resolves to the same rows the entity's reads do. The default admits every caller, as for an entity
     * that narrows no rows.
     * </p>
     *
     * @param  id the identifier of the entity whose trail is read.
     * @return    a {@link Mono} that completes empty when the trail may be read.
     */
    default Mono<Void> requireTrailReadable(final String id) {

        return Mono.empty();
    }

    /**
     * Reads a page of the entity's recorded revisions reactively, newest
     * first.
     *
     * @param  id   the identifier of the entity whose trail is read.
     * @param  page the 1-indexed page number.
     * @param  size the maximum number of revisions in the page.
     * @return      a {@link Mono} emitting the page of revisions.
     */
    @GetMapping("/{id}/history")
    default Mono<ResponseEntity<List<HistoryRevisionView>>> history(
        @PathVariable("id") final String id, @RequestParam(name = "page", defaultValue = FIRST_PAGE) final long page,
        @RequestParam(name = "size", defaultValue = DEFAULT_PAGE_SIZE) final int size) {

        final HistoryQuery query = HistoryQuery.of(auditedRef(id));
        return requireTrailReadable(id)
            .then(Mono.defer(() -> ReactorFlow
                .toFlux(getReactiveHistoryPort().findRevisions(query, PageRequest.ofPage(page, size, true)))
                .next()))
            .map(trail -> trail.content().stream().map(HistoryRevisionView::from).toList())
            .map(ResponseEntity::ok);
    }

    /**
     * Reads one recorded revision of the entity reactively.
     *
     * @param  id       the identifier of the entity whose trail is read.
     * @param  revision the revision to read.
     * @return          a {@link Mono} emitting {@code 200 OK} with the
     *                  revision, or {@code 404 Not Found} when the entity
     *                  has no such recorded revision.
     */
    @GetMapping("/{id}/history/{revision}")
    default Mono<ResponseEntity<HistoryRevisionView>> historyAt(
        @PathVariable("id") final String id, @PathVariable("revision") final long revision) {

        final HistoryQuery query = HistoryQuery.ofRevision(auditedRef(id), revision);
        return requireTrailReadable(id)
            .then(Mono.defer(() -> ReactorFlow.toFlux(getReactiveHistoryPort().findRevision(query)).next()))
            .map(HistoryRevisionView::from)
            .map(ResponseEntity::ok)
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * Names the trail of one entity in the caller's tenant.
     *
     * {@snippet :
     *
     * HistoryQuery query = HistoryQuery.of(auditedRef("019f8d62-74b2-7941-8ace-2fa3ae1b7cfa"));
     * }
     *
     * @param  id the identifier of the audited entity.
     * @return    the reference the trail is read by.
     */
    default AuditedRef auditedRef(final String id) {

        return new AuditedRef(historyEntityType(), id, currentTenant());
    }

    @Nullable
    private String currentTenant() {

        final TenantContext context = tenantContext();

        if (context == null) {

            return null;
        }
        return context.getCurrentTenant().map(String::valueOf).orElse(null);
    }
}
