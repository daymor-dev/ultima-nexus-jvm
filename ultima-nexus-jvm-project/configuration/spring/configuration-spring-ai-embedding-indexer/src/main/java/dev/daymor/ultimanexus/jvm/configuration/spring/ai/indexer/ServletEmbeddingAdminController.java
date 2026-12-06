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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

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
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;

/**
 * The embedding operator routes on the blocking stack: the same routes, rules and answers as
 * {@link EmbeddingAdminController}.
 *
 * <p>
 * The caller is decided from the security context of the request thread before the body is acted on and before anything
 * is read or queued. The indexer's work runs as a {@link CompletionStage}, so no servlet thread waits on it, and the
 * request's thread-local context (the tenant of a tenant-scoped collection) is captured into the work.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/admin/embeddings/tracks/reprocess {"all":true}
 * // -> 200 {"reason":"QUEUED","batches":2,"queued":100,"skipped":0,"deferred":0,"nextAfter":"9001","resumeAt":null}
 * }
 *
 * @author Malcolm Rozé
 * @see    AiEmbeddingIndexerProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/embeddings")
public class ServletEmbeddingAdminController {

    /** The operations once the caller is allowed. */
    private final EmbeddingAdmin admin;

    /** The authority a caller needs. */
    private final String authority;

    /**
     * Creates the controller.
     *
     * @param embeddingIndexer the indexer.
     * @param properties       the settings, whose admin group names the role.
     * @param runRoutes        the rules of the routes that start and follow a run.
     */
    public ServletEmbeddingAdminController(
        final EmbeddingIndexer embeddingIndexer, final AiEmbeddingIndexerProperties properties,
        final RunRoutes runRoutes) {

        this.admin = new EmbeddingAdmin(embeddingIndexer, runRoutes);
        this.authority = Objects.requireNonNull(properties.admin().authority(), "embedding indexer admin role");
    }

    /**
     * Lists the declared collections.
     *
     * @return the collections, 401 or 403.
     */
    @GetMapping
    public ResponseEntity<Object> collections() {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return refused(decision);
        }
        return admin.collections();
    }

    /**
     * Counts the live rows of a collection by the state of their vector.
     *
     * @param  name the collection name.
     * @return      the counts, 401, 403, 404 or 500.
     */
    @GetMapping("/{name}")
    public CompletionStage<ResponseEntity<Object>> status(@PathVariable final String name) {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return done(refused(decision));
        }
        return later(admin.status(name));
    }

    /**
     * Runs one sweep of a collection now.
     *
     * @param  name the collection name.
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
     * Reads where a run of a collection stands.
     *
     * @param  name  the collection name.
     * @param  runId the identifier a start route answered.
     * @return       the report, 400, 401, 403, 404 or 500.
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

    /**
     * Embeds rows of a collection again, whatever their vector says.
     *
     * @param  name the collection name.
     * @param  body the rows to embed again.
     * @return      the result with the rows and embedding requests queued, 400, 401, 403, 404 or 500.
     */
    @PostMapping("/{name}/reprocess")
    public CompletionStage<ResponseEntity<Object>> reprocess(
        @PathVariable final String name, @RequestBody final EmbeddingReprocessBody body) {

        final AdminDecision decision = decision();

        if (decision != AdminDecision.ALLOWED) {

            return done(refused(decision));
        }
        return later(admin.reprocess(name, body));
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
