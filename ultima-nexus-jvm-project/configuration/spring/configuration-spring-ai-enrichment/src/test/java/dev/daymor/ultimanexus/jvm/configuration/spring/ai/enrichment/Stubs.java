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

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichedItem;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentStamp;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.NoContext;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Reprocessing;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.RevertedRows;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Stand-ins for the beans the enrichment wiring needs.
 */
final class Stubs {

    /** The one field the stub source sends. */
    static final String TITLE = "title";

    /** The name of the stub source. */
    static final String NAME = "genres";

    /** The one row of the stub source that lacks a value. */
    static final String ROW = "row-1";

    /** The one row of the stub source that has a value. */
    static final String ENRICHED = "row-2";

    private Stubs() {

        // Not instantiable
    }

    /**
     * A model that must never be called by a sweep.
     *
     * @return the port.
     */
    static ReactiveAiStructuredPort model() {

        return new ReactiveAiStructuredPort() {

            @Override
            public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

                return ReactorFlow.toFlow(Mono.error(new AssertionError("a sweep must not call the model")));
            }
        };
    }

    /**
     * A source with one pending row that is never stored and one row that already has a value.
     */
    static final class Source implements EnrichmentSource<String, NoContext, String, String> {

        /** How many times the pending rows were read. */
        private final AtomicInteger readCount = new AtomicInteger();

        /** What the source offers to redo rows, empty for a source that does not. */
        private final Optional<Reprocessing<String>> offeredReprocessing;

        Source() {

            this(Optional.of(new EveryRow()));
        }

        private Source(final Optional<Reprocessing<String>> offered) {

            this.offeredReprocessing = offered;
        }

        /**
         * A source like this one that does not offer reprocessing.
         *
         * @return the source.
         */
        static Source withoutReprocessing() {

            return new Source(Optional.empty());
        }

        @Override
        public Optional<Reprocessing<String>> reprocessing() {

            return offeredReprocessing;
        }

        int reads() {

            return readCount.get();
        }

        @Override
        public EnrichmentDefinition definition() {

            return EnrichmentDefinition.of(NAME, 1).withFields(TITLE);
        }

        @Override
        public Class<String> answerType() {

            return String.class;
        }

        @Override
        public Flow.Publisher<String> pending(final int limit) {

            readCount.incrementAndGet();
            return ReactorFlow.toFlow(Flux.just(ROW));
        }

        @Override
        public Flow.Publisher<String> stillPending(final List<String> ids) {

            return ReactorFlow.toFlow(Flux.fromIterable(ids).filter(ROW::equals));
        }

        @Override
        public Flow.Publisher<String> existing(final List<String> ids) {

            return ReactorFlow.toFlow(Flux.fromIterable(ids).filter(id -> ROW.equals(id) || ENRICHED.equals(id)));
        }

        @Override
        public String idOf(final String row) {

            return row;
        }

        @Override
        public Map<String, String> fields(final String row) {

            return Map.of(TITLE, "T");
        }

        @Override
        public Flow.Publisher<NoContext> context(final List<String> rows) {

            return NoContext.publisher();
        }

        @Override
        public List<String> contextRows(final NoContext context) {

            return List.of();
        }

        @Override
        public String instructions(final NoContext context) {

            return "Pick.";
        }

        @Override
        public List<EnrichedItem<String>> items(final String answer) {

            return List.of();
        }

        @Override
        public Optional<String> invalid(final NoContext context, final String row, final String value) {

            return Optional.empty();
        }

        @Override
        public Flow.Publisher<Void> store(
            final NoContext context, final String row, final String value, final EnrichmentStamp stamp) {

            return ReactorFlow.toFlow(Mono.empty());
        }

        @Override
        public Flow.Publisher<Void> rejected(final List<Rejection> rejections) {

            return ReactorFlow.toFlow(Mono.empty());
        }
    }

    /**
     * Reads the two rows of the stub source whatever their value.
     */
    static final class EveryRow implements Reprocessing<String> {

        @Override
        public Flow.Publisher<String> rows(final List<String> ids, final RevertedRows reverted) {

            return ReactorFlow.toFlow(Flux.fromIterable(ids).filter(id -> ROW.equals(id) || ENRICHED.equals(id)));
        }

        @Override
        public Flow.Publisher<String> ids(final String after, final int limit, final RevertedRows reverted) {

            return ReactorFlow.toFlow(Flux.just(ENRICHED, ROW).sort().take(limit));
        }
    }

    /**
     * A job queue that accepts everything.
     */
    static final class Queue implements ReactiveJobQueuePort {

        /** How many jobs were offered. */
        private final AtomicInteger offeredCount = new AtomicInteger();

        /** The tenant each offer's pipeline carried, empty for none. */
        private final List<String> carriedTenants = new CopyOnWriteArrayList<>();

        int offered() {

            return offeredCount.get();
        }

        List<String> carried() {

            return List.copyOf(carriedTenants);
        }

        @Override
        public Flow.Publisher<Job> enqueue(final JobRequest request) {

            return ReactorFlow.toFlow(Mono.deferContextual(context -> {

                offeredCount.incrementAndGet();
                carriedTenants.add(context.getOrDefault(TenantPropagation.CONTEXT_KEY, ""));
                return Mono.just(new Job("1", request, JobState.PENDING, 0, null, Instant.EPOCH, Instant.EPOCH));
            }));
        }

        @Override
        public Flow.Publisher<Job> jobs(final String kind, final String key) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> latest(final String kind, final Collection<String> keys) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> find(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> retry(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> cancel(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }
    }
}
