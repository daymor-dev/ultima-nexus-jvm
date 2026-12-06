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
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;

/**
 * Lists the indexed collections, counts their live rows, runs one sweep now and embeds given rows again, for the
 * operator role only, on the reactive stack ({@link ServletEmbeddingAdminController} is the blocking peer).
 *
 * <p>
 * The decision is made from the authenticated caller alone, before the name is looked at, before a request body is read
 * and before anything is read or queued: {@code 401} without a caller, {@code 403} without the authority. Run-now is
 * the same bounded sweep as the schedule (same quota allowance, same batch limits, same dedupe), so calling it
 * repeatedly queues the same batches once. Reprocess is the explicit redo of rows whatever their vector says: it spends
 * embedding requests, so it is the operator's alone, bounded by the same limits and allowance, and reports the rows and
 * embedding requests it queued. Answers carry fixed reasons and counts, never a text, a vector or an exception message.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/admin/embeddings/tracks/run
 * // -> 200 {"name":"tracks","reason":"QUEUED","batches":2,"items":100,"removed":0,"resumeAt":null}
 * // GET /api/admin/embeddings/tracks
 * // -> 200 {"source":"tracks","rows":1200,"current":1100,"pending":100,"conflicts":0}
 * // POST /api/admin/embeddings/tracks/reprocess {"ids":["42"]}
 * // -> 200 {"reason":"QUEUED","batches":1,"queued":1,"skipped":0,"deferred":0,"nextAfter":null,"resumeAt":null}
 * }
 *
 * @author Malcolm Rozé
 * @see    AiEmbeddingIndexerProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/embeddings")
public class EmbeddingAdminController {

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
    public EmbeddingAdminController(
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
    public Mono<ResponseEntity<Object>> collections() {

        return decision().map(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return refused(decision);
            }
            return admin.collections();
        });
    }

    /**
     * Counts the live rows of a collection by the state of their vector.
     *
     * @param  name the collection name.
     * @return      the counts, 401, 403, 404 or 500.
     */
    @GetMapping("/{name}")
    public Mono<ResponseEntity<Object>> status(@PathVariable final String name) {

        return decision().flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(refused(decision));
            }
            return admin.status(name);
        });
    }

    /**
     * Runs one sweep of a collection now.
     *
     * @param  name the collection name.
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
     * Reads where a run of a collection stands.
     *
     * @param  name  the collection name.
     * @param  runId the identifier a start route answered.
     * @return       the report, 400, 401, 403, 404 or 500.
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
     * Embeds rows of a collection again, whatever their vector says.
     *
     * @param  name the collection name.
     * @param  body the rows to embed again; read only once the caller is allowed.
     * @return      the result with the rows and embedding requests queued, 400 for a request that names no rows or
     *              cannot be queued as given, 401, 403, 404 for an unknown collection, or 500.
     */
    @PostMapping("/{name}/reprocess")
    public Mono<ResponseEntity<Object>> reprocess(
        @PathVariable final String name, @RequestBody final Mono<EmbeddingReprocessBody> body) {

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
     * The error of a name no collection has.
     *
     * @return the error body.
     */
    static AdminError collectionNotFound() {

        return EmbeddingAdmin.collectionNotFound();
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
