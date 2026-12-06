/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminDecision;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

/**
 * Lists the enrichment sources, runs one sweep now, enqueues given rows now, and has the AI redo rows, for the operator
 * role only, on the reactive stack ({@link ServletEnrichmentAdminController} is the blocking peer).
 *
 * <p>
 * The decision is made from the authenticated caller alone, before the source name is looked at, before a request body
 * is read, and before anything is read or queued: {@code 401} without a caller, {@code 403} without the authority.
 * Run-now is the same bounded sweep as the schedule (same quota allowance, same batch limits, same dedupe), so calling
 * it repeatedly queues the same batches once. Enqueue is the engine's enqueue by identifier: the same allowance, at
 * most {@code batchSize * maxBatchesPerRun} identifiers, a row already queued is not queued twice. Reprocess is the
 * engine's explicit redo of rows whatever their value: it spends model calls, so it is the operator's alone, bounded
 * by the same limits and allowance, and reports the rows and model calls it queued. Answers carry fixed reasons and
 * counts, never an item value, a prompt or an exception message.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/admin/enrichment/track-tags/run
 * // -> 200 {"name":"track-tags","reason":"QUEUED","batches":3,"items":57,"resumeAt":null}
 * // POST /api/admin/enrichment/track-tags/enqueue {"ids":["42"]}
 * // -> 200 {"name":"track-tags","reason":"QUEUED","batches":1,"queued":1,"skipped":0,"deferred":0,"resumeAt":null}
 * // POST /api/admin/enrichment/track-tags/reprocess {"ids":["42"],"includeReverted":false}
 * // -> 200 {"source":"track-tags","reason":"QUEUED","batches":1,"queued":1,"skippedReverted":0,"deferred":0,
 * // "nextAfter":null,"resumeAt":null}
 * }
 *
 * @author Malcolm Rozé
 * @see    AiEnrichmentProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/enrichment")
public class EnrichmentAdminController {

    /** The operations once the caller is allowed. */
    private final EnrichmentAdmin admin;

    /** The authority a caller needs. */
    private final String authority;

    /**
     * Creates the controller with the default retention of a run (24 hours).
     *
     * @param enrichmentEngine the engine.
     * @param properties       the settings, whose admin group names the role.
     */
    public EnrichmentAdminController(final EnrichmentEngine enrichmentEngine, final AiEnrichmentProperties properties) {

        this(enrichmentEngine, properties, new RunRoutes(Clock.systemUTC(), EnrichmentAdmin.DEFAULT_RETENTION));
    }

    /**
     * Creates the controller.
     *
     * @param enrichmentEngine the engine.
     * @param properties       the settings, whose admin group names the role.
     * @param runRoutes        the rules every route that starts or follows a run shares.
     */
    public EnrichmentAdminController(
        final EnrichmentEngine enrichmentEngine, final AiEnrichmentProperties properties, final RunRoutes runRoutes) {

        this.admin = new EnrichmentAdmin(enrichmentEngine, runRoutes);
        this.authority = Objects.requireNonNull(properties.admin().authority(), "enrichment admin role");
    }

    /**
     * Lists the declared sources.
     *
     * @return the sources, 401 or 403.
     */
    @GetMapping
    public Mono<ResponseEntity<Object>> sources() {

        return decision().map(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return refused(decision);
            }
            return admin.sources();
        });
    }

    /**
     * Runs one sweep of a source now.
     *
     * @param  name the source name.
     * @return      the sweep, 401, 403, 404 or 500.
     */
    @PostMapping("/{name}/run")
    public Mono<ResponseEntity<Object>> run(@PathVariable final String name) {

        return decision().flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(refused(decision));
            }
            return admin.run(name);
        });
    }

    /**
     * Enqueues given rows of a source now.
     *
     * @param  name the source name.
     * @param  body the identifiers; read only once the caller is allowed.
     * @return      the enqueue, 400 for a missing, empty, invalid or too long list of identifiers, 401, 403, 404 for an
     *              unknown source or identifiers no row has, or 500.
     */
    @PostMapping("/{name}/enqueue")
    public Mono<ResponseEntity<Object>> enqueue(
        @PathVariable final String name, @RequestBody final Mono<EnqueueRequest> body) {

        return decision().flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(refused(decision));
            }
            return body.map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(request -> admin.enqueue(name, request.orElse(null)));
        });
    }

    /**
     * Has the AI redo rows of a source, whatever their value.
     *
     * @param  name the source name.
     * @param  body the rows to redo; read only once the caller is allowed.
     * @return      the result with the rows and model calls queued, 400 for a request that names no rows or asks for
     *              both named and all rows, 401, 403, 404 for an unknown source or identifiers no row has, 409 for a
     *              source that does not offer reprocessing, or 500.
     */
    @PostMapping("/{name}/reprocess")
    public Mono<ResponseEntity<Object>> reprocess(
        @PathVariable final String name, @RequestBody final Mono<ReprocessBody> body) {

        return decision().flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(refused(decision));
            }
            return body.map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(request -> admin.reprocess(name, request.orElse(null)));
        });
    }

    /**
     * Reads where a run stands.
     *
     * @param  name  the source name.
     * @param  runId the identifier a start route answered.
     * @return       the report, or the refusal.
     */
    @GetMapping("/{name}/runs/{runId}")
    public Mono<ResponseEntity<Object>> progress(@PathVariable final String name, @PathVariable final String runId) {

        return decision().flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(refused(decision));
            }
            return admin.progress(name, runId);
        });
    }

    /**
     * The error of a source name no source has.
     *
     * @return the error body.
     */
    static AdminError sourceNotFound() {

        return EnrichmentAdmin.sourceNotFound();
    }

    /**
     * The error of a list of identifiers that cannot be enqueued as given.
     *
     * @return the error body.
     */
    static AdminError invalidIds() {

        return EnrichmentAdmin.invalidIds();
    }

    private Mono<AdminDecision> decision() {

        return ReactiveSecurityContextHolder.getContext()
            .map(SecurityContext::getAuthentication)
            .map(caller -> AdminDecision.of(caller, authority))
            .defaultIfEmpty(AdminDecision.UNAUTHENTICATED);
    }

    private static ResponseEntity<Object> refused(final AdminDecision decision) {

        if (decision == AdminDecision.UNAUTHENTICATED) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(AdminError.unauthenticated());
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(AdminError.forbidden());
    }
}
