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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessStarted;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;

/**
 * What the embedding operator routes do once the caller is allowed, shared by the servlet and the reactive controllers
 * so both answer exactly the same.
 *
 * <p>
 * The caller is decided before anything here runs. Answers carry fixed reasons and counts, never a text, a vector or an
 * exception message.
 * </p>
 *
 * {@snippet :
 *
 * Mono<ResponseEntity<Object>> answer = admin.reprocess("tracks", new EmbeddingReprocessBody(ids, null, null));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddingAdmin {

    /** Reports what could not be run. */
    private static final Logger LOG = LoggerFactory.getLogger(EmbeddingAdmin.class);

    /** The names a collection may have. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    /** The indexer. */
    private final EmbeddingIndexer indexer;

    /** The rules of the routes that start and follow a run. */
    private final RunRoutes runs;

    /**
     * Creates the operations.
     *
     * @param embeddingIndexer the indexer.
     * @param runRoutes        the rules of the routes that start and follow a run.
     */
    public EmbeddingAdmin(final EmbeddingIndexer embeddingIndexer, final RunRoutes runRoutes) {

        this.indexer = Objects.requireNonNull(embeddingIndexer, "indexer");
        this.runs = Objects.requireNonNull(runRoutes, "runs");
    }

    /**
     * Lists the declared collections.
     *
     * @return the collections.
     */
    ResponseEntity<Object> collections() {

        final List<CollectionView> views = indexer.names()
            .stream()
            .map(name -> indexer.definition(name)
                .map(definition -> CollectionView.of(definition, indexer.enabled(name))))
            .flatMap(Optional::stream)
            .toList();

        return ResponseEntity.ok(Map.of("collections", views));
    }

    /**
     * Counts the live rows of a collection by the state of their vector.
     *
     * @param  name the collection name.
     * @return      the counts, 404 or 500.
     */
    Mono<ResponseEntity<Object>> status(final String name) {

        return ofKnown(name,
            () -> indexer.status(name)
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .onErrorResume(failure -> failed("status", name, failure)));
    }

    /**
     * Runs one sweep of a collection now.
     *
     * @param  name the collection name.
     * @return      the sweep, 404 or 500.
     */
    Mono<ResponseEntity<Object>> run(final String name) {

        return ofKnown(name, () -> {

            final Instant startedAt = runs.now();

            return indexer.sweep(name)
                .<ResponseEntity<Object>>map(sweep -> ResponseEntity
                    .ok(SweepView.of(sweep, runs.ref(RunHandle.EMBEDDING, name, startedAt, sweep.batches()))))
                .onErrorResume(failure -> failed("sweep", name, failure));
        });
    }

    /**
     * Reads where a run of a collection stands.
     *
     * @param  name  the collection name.
     * @param  runId the identifier a start route answered.
     * @return       the report, 400 for an identifier the server did not write, 404 for an unknown collection or a
     *               run of other work or older than the retention, or 500.
     */
    Mono<ResponseEntity<Object>> progress(final String name, final String runId) {

        return ofKnown(name, () -> {

            final RunRoutes.Lookup lookup = runs.lookup(RunHandle.EMBEDDING, name, runId);

            if (lookup.isRefused()) {

                return Mono.just(lookup.answer());
            }
            final RunHandle handle = lookup.accepted();

            return indexer.progress(handle)
                .<ResponseEntity<Object>>map(progress -> runs.answer(RunRef.of(handle), progress, null))
                .onErrorResume(failure -> failed("progress", name, failure));
        });
    }

    /**
     * Embeds rows of a collection again, whatever their vector says.
     *
     * @param  name the collection name.
     * @param  body the request, {@code null} when the body was missing.
     * @return      the result with the rows and embedding requests queued, 400 for a request that names no rows, asks
     *              for both named and all rows, or names identifiers that cannot be queued, 404 or 500.
     */
    Mono<ResponseEntity<Object>> reprocess(final String name, final @Nullable EmbeddingReprocessBody body) {

        return ofKnown(name, () -> {

            final Optional<EmbeddingReprocessRequest> request
                = Optional.ofNullable(body).flatMap(EmbeddingReprocessBody::toRequest);

            if (request.isEmpty()) {

                return Mono.just(error(HttpStatus.BAD_REQUEST, invalidReprocess()));
            }
            final Instant startedAt = runs.now();

            return indexer.reprocess(name, request.get())
                .<ResponseEntity<Object>>map(result -> ResponseEntity.ok(EmbeddingReprocessStarted.of(result,
                    runs.ref(RunHandle.EMBEDDING, name, startedAt, result.batches()))))
                .onErrorResume(IllegalArgumentException.class,
                    refused -> Mono.just(error(HttpStatus.BAD_REQUEST, invalidReprocess())))
                .onErrorResume(failure -> failed("reprocess", name, failure));
        });
    }

    /**
     * The error of a name no collection has.
     *
     * @return the error body.
     */
    static AdminError collectionNotFound() {

        return new AdminError("collection-not-found", "No embedding collection is registered under that name.");
    }

    /**
     * The error of a reprocess request that cannot be queued as given.
     *
     * @return the error body.
     */
    static AdminError invalidReprocess() {

        return new AdminError("invalid-reprocess", "Give between one and batchSize * maxBatchesPerRun identifiers "
            + "matching [A-Za-z0-9._:@-]{1,100}, or all=true with an optional after; never both.");
    }

    private
        Mono<ResponseEntity<Object>> ofKnown(final String name, final Supplier<Mono<ResponseEntity<Object>>> action) {

        if (!NAME.matcher(name).matches() || indexer.definition(name).isEmpty()) {

            return Mono.just(error(HttpStatus.NOT_FOUND, collectionNotFound()));
        }
        return action.get();
    }

    private static
        Mono<ResponseEntity<Object>> failed(final String action, final String name, final Throwable failure) {

        LOG.warn("The embedding {} of collection {} failed.", action, name, failure);
        return Mono.just(error(HttpStatus.INTERNAL_SERVER_ERROR, AdminError.runFailed()));
    }

    private static ResponseEntity<Object> error(final HttpStatus status, final AdminError body) {

        return ResponseEntity.status(status).body(body);
    }
}
