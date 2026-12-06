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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.history;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRevisionView;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Spring web controller interface serving an entity's audit trail.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose
 * {@code GET /{id}/history} — the entity's recorded revisions, newest
 * first and paginated — and {@code GET /{id}/history/{revision}} for a
 * single past revision. Both read through the neutral
 * {@link HistoryPort}, so the same controller serves a JPA, jOOQ, or
 * R2DBC store unchanged.
 * </p>
 *
 * <p>
 * The port resolved here is the disclosing one, so a field the caller may
 * not see is masked or omitted in a revision exactly as it is on the
 * entity itself — the audit trail cannot be used to read around a field
 * restriction. The trail is scoped to the caller's tenant through
 * {@link #tenantContext()}, and path-level authorization is enforced
 * ahead of the handler by the framework's security filter chain, as for
 * the entity's other reads.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/orders")
 * public class OrderHistoryController implements MvcControllerHistory {
 *
 *     @Override
 *     public HistoryPort getHistoryPort() {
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
 * @see    HistoryPort
 * @see    HistoryRecord
 * @since  0.9.0
 */
public interface MvcControllerHistory {

    /** The default number of revisions a trail page carries. */
    String DEFAULT_PAGE_SIZE = "20";

    /** The default page read when the caller names none, matching the framework's 1-indexed pages. */
    String FIRST_PAGE = "1";

    /**
     * Returns the port the trail is read through.
     *
     * @return the history port.
     */
    HistoryPort getHistoryPort();

    /**
     * Returns the simple name of the entity whose trail this controller
     * serves.
     *
     * @return the entity simple name.
     */
    String historyEntityType();

    /**
     * Returns the current-tenant seam scoping the trail, or {@code null}
     * in a single-tenant application.
     *
     * @return the tenant context, or {@code null}.
     */
    @Nullable
    default TenantContext tenantContext() {

        return null;
    }

    /**
     * Refuses a trail the caller may not read, before any revision is loaded.
     *
     * <p>
     * The trail is keyed by identifier alone, so a controller serving an entity whose rows belong to a subject
     * overrides this to read the row through the entity's own by-identifier read: that read is narrowed to the
     * caller's rows, and an exception it throws ({@code NotFoundException}) is the {@code 404} the entity
     * itself answers with. The default admits every caller, as for an entity that narrows no rows.
     * </p>
     *
     * @param id the identifier of the entity whose trail is read.
     */
    default void requireTrailReadable(final String id) {

        // An entity that narrows no rows has no row to check
    }

    /**
     * Reads a page of the entity's recorded revisions, newest first.
     *
     * @param  id   the identifier of the entity whose trail is read.
     * @param  page the 1-indexed page number.
     * @param  size the maximum number of revisions in the page.
     * @return      a {@link ResponseEntity} carrying the page of
     *              revisions.
     */
    @GetMapping("/{id}/history")
    default ResponseEntity<List<HistoryRevisionView>> history(
        @PathVariable("id") final String id, @RequestParam(name = "page", defaultValue = FIRST_PAGE) final long page,
        @RequestParam(name = "size", defaultValue = DEFAULT_PAGE_SIZE) final int size) {

        requireTrailReadable(id);
        final Page<HistoryRecord> trail
            = getHistoryPort().findRevisions(HistoryQuery.of(auditedRef(id)), PageRequest.ofPage(page, size, true));
        return ResponseEntity.ok(trail.content().stream().map(HistoryRevisionView::from).toList());
    }

    /**
     * Reads one recorded revision of the entity.
     *
     * @param  id       the identifier of the entity whose trail is read.
     * @param  revision the revision to read.
     * @return          a {@link ResponseEntity} carrying the revision,
     *                  or {@code 404} when the entity has no such
     *                  recorded revision.
     */
    @GetMapping("/{id}/history/{revision}")
    default ResponseEntity<HistoryRevisionView> historyAt(
        @PathVariable("id") final String id, @PathVariable("revision") final long revision) {

        requireTrailReadable(id);
        return getHistoryPort().findRevision(HistoryQuery.ofRevision(auditedRef(id), revision))
            .map(HistoryRevisionView::from)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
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
