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
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessStarted;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

/**
 * What the enrichment operator routes do once the caller is allowed, shared by the servlet and the reactive
 * controllers so both answer exactly the same.
 *
 * <p>
 * The caller is decided before anything here runs. Answers carry fixed reasons and counts, never an item value, a
 * prompt or an exception message.
 * </p>
 *
 * {@snippet :
 *
 * Mono<ResponseEntity<Object>> answer = admin.reprocess("track-tags", new ReprocessBody(ids, null, null, null));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EnrichmentAdmin {

    /** How long a run can be followed when the routes are not configured: one day. */
    static final Duration DEFAULT_RETENTION = Duration.ofDays(1);

    /** Reports what could not be run. */
    private static final Logger LOG = LoggerFactory.getLogger(EnrichmentAdmin.class);

    /** The names a source may have. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    /** The engine. */
    private final EnrichmentEngine engine;

    /** The rules every route that starts or follows a run shares. */
    private final RunRoutes runs;

    /**
     * Creates the operations with the default retention of a run (24 hours) and the system clock.
     *
     * @param enrichmentEngine the engine.
     */
    public EnrichmentAdmin(final EnrichmentEngine enrichmentEngine) {

        this(enrichmentEngine, new RunRoutes(Clock.systemUTC(), DEFAULT_RETENTION));
    }

    /**
     * Creates the operations.
     *
     * @param enrichmentEngine the engine.
     * @param runRoutes        the rules every route that starts or follows a run shares.
     */
    public EnrichmentAdmin(final EnrichmentEngine enrichmentEngine, final RunRoutes runRoutes) {

        this.engine = Objects.requireNonNull(enrichmentEngine, "engine");
        this.runs = Objects.requireNonNull(runRoutes, "runRoutes");
    }

    /**
     * Lists the declared sources.
     *
     * @return the sources.
     */
    ResponseEntity<Object> sources() {

        final List<SourceView> views
            = engine.names().stream().map(engine::definition).flatMap(Optional::stream).map(SourceView::of).toList();

        return ResponseEntity.ok(Map.of("sources", views));
    }

    /**
     * Runs one sweep of a source now.
     *
     * @param  name the source name.
     * @return      the sweep, 404 or 500.
     */
    Mono<ResponseEntity<Object>> run(final String name) {

        if (unknown(name)) {

            return Mono.just(error(HttpStatus.NOT_FOUND, sourceNotFound()));
        }
        final Instant startedAt = runs.now();

        return engine.sweep(name)
            .<ResponseEntity<Object>>map(result -> ResponseEntity
                .ok(SweepView.of(result, runs.ref(RunHandle.ENRICHMENT, name, startedAt, result.batches()))))
            .onErrorResume((final Throwable failure) -> {

                LOG.warn("The enrichment sweep of source {} failed.", name, failure);
                return Mono.just(error(HttpStatus.INTERNAL_SERVER_ERROR, AdminError.runFailed()));
            });
    }

    /**
     * Enqueues given rows of a source now.
     *
     * @param  name the source name.
     * @param  body the identifiers, {@code null} when the body was missing.
     * @return      the enqueue, 400 for a missing, empty, invalid or too long list, 404 or 500.
     */
    Mono<ResponseEntity<Object>> enqueue(final String name, final @Nullable EnqueueRequest body) {

        if (unknown(name)) {

            return Mono.just(error(HttpStatus.NOT_FOUND, sourceNotFound()));
        }

        final List<String> ids = idsOf(Optional.ofNullable(body).map(EnqueueRequest::ids).orElse(null));

        if (ids.isEmpty()) {

            return Mono.just(error(HttpStatus.BAD_REQUEST, invalidIds()));
        }
        final Instant startedAt = runs.now();

        return engine.enqueue(name, ids)
            .<ResponseEntity<Object>>map(result -> ResponseEntity
                .ok(EnqueueView.of(result, runs.ref(RunHandle.ENRICHMENT, name, startedAt, result.batches()))))
            .onErrorResume(EnrichmentRequestException.class, refused -> Mono.just(refusal(refused)))
            .onErrorResume((final Throwable failure) -> {

                LOG.warn("The enrichment enqueue of source {} failed.", name, failure);
                return Mono.just(error(HttpStatus.INTERNAL_SERVER_ERROR, AdminError.runFailed()));
            });
    }

    /**
     * Has the AI redo rows of a source, whatever their value.
     *
     * @param  name the source name.
     * @param  body the request, {@code null} when the body was missing.
     * @return      the result with the rows and model calls queued, 400 for a request that names no rows or asks for
     *              both named and all rows, 404 for an unknown source or identifiers no row has, 409 for a source that
     *              does not offer reprocessing, or 500.
     */
    Mono<ResponseEntity<Object>> reprocess(final String name, final @Nullable ReprocessBody body) {

        if (unknown(name)) {

            return Mono.just(error(HttpStatus.NOT_FOUND, sourceNotFound()));
        }

        final Optional<ReprocessRequest> request = Optional.ofNullable(body).flatMap(ReprocessBody::toRequest);

        if (request.isEmpty()) {

            return Mono.just(error(HttpStatus.BAD_REQUEST, invalidReprocess()));
        }
        final Instant startedAt = runs.now();

        return engine.reprocess(name, request.get())
            .<ResponseEntity<Object>>map(result -> ResponseEntity
                .ok(ReprocessStarted.of(result, runs.ref(RunHandle.ENRICHMENT, name, startedAt, result.batches()))))
            .onErrorResume(EnrichmentRequestException.class, refused -> Mono.just(refusal(refused)))
            .onErrorResume((final Throwable failure) -> {

                LOG.warn("The enrichment reprocess of source {} failed.", name, failure);
                return Mono.just(error(HttpStatus.INTERNAL_SERVER_ERROR, AdminError.runFailed()));
            });
    }

    /**
     * Reads where a run of a source stands, from the batches the job queue holds for it.
     *
     * @param  name  the source name.
     * @param  runId the identifier a start route answered.
     * @return       the report, 400 for an identifier that is not one, 404 for an unknown source, a run of other work
     *               or one older than the retention, or 500.
     */
    Mono<ResponseEntity<Object>> progress(final String name, final String runId) {

        if (unknown(name)) {

            return Mono.just(error(HttpStatus.NOT_FOUND, sourceNotFound()));
        }

        final RunRoutes.Lookup lookup = runs.lookup(RunHandle.ENRICHMENT, name, runId);

        if (lookup.isRefused()) {

            return Mono.just(lookup.answer());
        }

        final RunHandle handle = lookup.accepted();

        return engine.progress(handle)
            .<ResponseEntity<Object>>map(progress -> runs.answer(RunRef.of(handle), progress, null))
            .onErrorResume(EnrichmentRequestException.class, refused -> Mono.just(refusal(refused)))
            .onErrorResume((final Throwable failure) -> {

                LOG.warn("The progress of an enrichment run of source {} could not be read.", name, failure);
                return Mono.just(error(HttpStatus.INTERNAL_SERVER_ERROR, AdminError.runFailed()));
            });
    }

    /**
     * The error of a source name no source has.
     *
     * @return the error body.
     */
    static AdminError sourceNotFound() {

        return new AdminError("source-not-found", "No enrichment source is registered under that name.");
    }

    /**
     * The error of a list of identifiers that cannot be enqueued as given.
     *
     * @return the error body.
     */
    static AdminError invalidIds() {

        return new AdminError("invalid-ids",
            "Give between one and batchSize * maxBatchesPerRun identifiers matching [A-Za-z0-9._:@-]{1,100}.");
    }

    /**
     * The error of a reprocess request that is neither named rows nor all rows.
     *
     * @return the error body.
     */
    static AdminError invalidReprocess() {

        return new AdminError("invalid-reprocess",
            "Give ids, or all=true with an optional after, never both; after only with all.");
    }

    /**
     * The error of a source that does not offer reprocessing.
     *
     * @return the error body.
     */
    static AdminError notReprocessable() {

        return new AdminError("not-reprocessable", EnrichmentRequestException.Reason.NOT_REPROCESSABLE.message());
    }

    private static boolean unknownName(final String name) {

        return !NAME.matcher(name).matches();
    }

    private boolean unknown(final String name) {

        return unknownName(name) || engine.definition(name).isEmpty();
    }

    private static List<String> idsOf(final @Nullable List<@Nullable String> ids) {

        if (ids == null || ids.isEmpty() || ids.contains(null)) {

            return List.of();
        }
        return ids.stream().map(Objects::requireNonNull).toList();
    }

    private static ResponseEntity<Object> refusal(final EnrichmentRequestException refused) {

        return switch (refused.reason()) {

            case UNKNOWN_ID -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(RowsNotFound.of(refused.ids()));
            case UNKNOWN_SOURCE -> error(HttpStatus.NOT_FOUND, sourceNotFound());
            case INVALID_ID, TOO_MANY_IDS -> error(HttpStatus.BAD_REQUEST, invalidIds());
            case NOT_REPROCESSABLE -> error(HttpStatus.CONFLICT, notReprocessable());
        };
    }

    private static ResponseEntity<Object> error(final HttpStatus status, final AdminError body) {

        return ResponseEntity.status(status).body(body);
    }
}
