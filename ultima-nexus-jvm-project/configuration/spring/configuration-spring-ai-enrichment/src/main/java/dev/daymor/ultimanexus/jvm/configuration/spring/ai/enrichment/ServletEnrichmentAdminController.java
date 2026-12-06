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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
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
 * The enrichment operator routes on the blocking stack: the same routes, rules and answers as
 * {@link EnrichmentAdminController}.
 *
 * <p>
 * The caller is decided from the security context of the request thread before the body is acted on and before anything
 * is read or queued. The engine's work runs as a {@link CompletionStage}, so no servlet thread waits on it, and the
 * request's thread-local context (the tenant of a tenant-scoped source) is captured into the work. The body of a route
 * is required: a request with none is answered {@code 400} by the framework.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/admin/enrichment/track-tags/reprocess {"all":true}
 * // -> 200 {"source":"track-tags","reason":"QUEUED","batches":3,"queued":57,"skippedReverted":0,"deferred":0,
 * // "nextAfter":"9001","resumeAt":null}
 * }
 *
 * @author Malcolm Rozé
 * @see    AiEnrichmentProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/enrichment")
public class ServletEnrichmentAdminController {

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
    public ServletEnrichmentAdminController(
        final EnrichmentEngine enrichmentEngine, final AiEnrichmentProperties properties) {

        this(enrichmentEngine, properties, new RunRoutes(Clock.systemUTC(), EnrichmentAdmin.DEFAULT_RETENTION));
    }

    /**
     * Creates the controller.
     *
     * @param enrichmentEngine the engine.
     * @param properties       the settings, whose admin group names the role.
     * @param runRoutes        the rules every route that starts or follows a run shares.
     */
    public ServletEnrichmentAdminController(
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
    public ResponseEntity<Object> sources() {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return refused(decision);
        }
        return admin.sources();
    }

    /**
     * Runs one sweep of a source now.
     *
     * @param  name the source name.
     * @return      the sweep, 401, 403, 404 or 500.
     */
    @PostMapping("/{name}/run")
    public CompletionStage<ResponseEntity<Object>> run(@PathVariable final String name) {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return done(refused(decision));
        }
        return later(admin.run(name));
    }

    /**
     * Enqueues given rows of a source now.
     *
     * @param  name the source name.
     * @param  body the identifiers.
     * @return      the enqueue, 400, 401, 403, 404 or 500.
     */
    @PostMapping("/{name}/enqueue")
    public CompletionStage<ResponseEntity<Object>> enqueue(
        @PathVariable final String name, @RequestBody final EnqueueRequest body) {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return done(refused(decision));
        }
        return later(admin.enqueue(name, body));
    }

    /**
     * Has the AI redo rows of a source, whatever their value.
     *
     * @param  name the source name.
     * @param  body the rows to redo.
     * @return      the result with the rows and model calls queued, 400, 401, 403, 404, 409 or 500.
     */
    @PostMapping("/{name}/reprocess")
    public CompletionStage<ResponseEntity<Object>> reprocess(
        @PathVariable final String name, @RequestBody final ReprocessBody body) {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return done(refused(decision));
        }
        return later(admin.reprocess(name, body));
    }

    /**
     * Reads where a run stands.
     *
     * @param  name  the source name.
     * @param  runId the identifier a start route answered.
     * @return       the report, or the refusal.
     */
    @GetMapping("/{name}/runs/{runId}")
    public CompletionStage<ResponseEntity<Object>> progress(
        @PathVariable final String name, @PathVariable final String runId) {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return done(refused(decision));
        }
        return later(admin.progress(name, runId));
    }

    private AdminDecision decision() {

        return AdminDecision.of(SecurityContextHolder.getContext().getAuthentication(), authority);
    }

    private static CompletionStage<ResponseEntity<Object>> later(final Mono<ResponseEntity<Object>> work) {

        return work.contextCapture().toFuture();
    }

    private static CompletionStage<ResponseEntity<Object>> done(final ResponseEntity<Object> answer) {

        return CompletableFuture.completedFuture(answer);
    }

    private static ResponseEntity<Object> refused(final AdminDecision decision) {

        if (decision == AdminDecision.UNAUTHENTICATED) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(AdminError.unauthenticated());
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(AdminError.forbidden());
    }
}
