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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryAtException;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiJobFailures;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Runs one batch of one source: asks the model only for the rows still missing, keeps the valid answers, reports the
 * rest to the source, and turns a quota refusal into a retry at the instant the quota opens. The budget is read again
 * before the model is called, so batches queued while the quota still had room (by sweeps, enqueues and triggers
 * alike) never spend the requests kept for interactive use: such a batch waits for the quota to open instead.
 */
final class BatchRunner {

    /** Why a batch waits although the governor would still accept a call: the reserve is for interactive use. */
    private static final String SPENT = "The AI quota left for background enrichment is spent.";

    /** The detail of a row of a batch that was given up. */
    private static final String GAVE_UP = "the batch was given up";

    /** The structured port, governed by the quota when it is enabled. */
    private final ReactiveAiStructuredPort ai;

    /** What the quota leaves background work; read again before every model call. */
    private final BatchBudget budget;

    /** The time source for the retry-after. */
    private final Clock clock;

    /** Settles the answers. */
    private final BatchSettler settler;

    BatchRunner(
        final ReactiveAiStructuredPort structured, final BatchBudget batchBudget, final Clock timeSource,
        final EnrichmentObserver recorder) {

        this.ai = structured;
        this.budget = batchBudget;
        this.clock = timeSource;
        this.settler = new BatchSettler(timeSource, recorder);
    }

    Mono<Void> runPayload(final EnrichmentSource<?, ?, ?, ?> source, final String text) {

        final BatchPayload payload = BatchPayload.decode(text, source.definition().batchSize());

        if (payload.version() != source.definition().promptVersion()) {

            return Mono.empty();
        }
        return run(source, payload);
    }

    Mono<Void> giveUpPayload(final EnrichmentSource<?, ?, ?, ?> source, final String text) {

        final BatchPayload payload = BatchPayload.decode(text, source.definition().batchSize());

        if (payload.mode().reprocess()) {

            return Mono.empty();
        }
        return giveUp(source, payload.ids());
    }

    <I, C, A, R> Mono<Void> run(final EnrichmentSource<I, C, A, R> source, final BatchPayload payload) {

        return BatchRows.of(source, payload).collectList().flatMap(rows -> {

            if (rows.isEmpty()) {

                return Mono.empty();
            }
            return budget.allowance().flatMap(allowance -> {

                if (allowance.batches() == 0) {

                    return Mono.error(new JobRetryAtException(SPENT, Objects.requireNonNull(allowance.resumeAt()),
                        AiJobFailures.QUOTA_EXHAUSTED_KEY, null));
                }
                return ask(source, rows);
            });
        });
    }

    private <I, C, A, R> Mono<Void> ask(final EnrichmentSource<I, C, A, R> source, final List<I> rows) {

        return ReactorFlow.toMono(source.context(rows))
            .switchIfEmpty(Mono.error(() -> new NonRetryableJobException("An enrichment source emitted no context.")))
            .flatMap(context -> complete(source, context, rows));
    }

    private <I, C, A, R> Mono<Void> complete(
        final EnrichmentSource<I, C, A, R> source, final C context, final List<I> rows) {

        final EnrichmentDefinition definition = source.definition();
        final List<Map<String, String>> sent = SentRows.of(source, rows);
        final List<Map<String, String>> reference = SentRows.of(source, source.contextRows(context));
        final AiPrompt prompt = new AiPrompt(definition.model(), PromptBuilder.system(source.instructions(context)),
            PromptBuilder.user(definition, sent, reference));

        return ReactorFlow.toMono(ai.complete(prompt, source.answerType()))
            .onErrorMap(QuotaExhausted.class, refused -> AiJobFailures.of(refused, "The AI quota is spent."))
            .onErrorMap(AiClientException.class, client -> AiJobFailures.of(client, clock))
            .flatMap(response -> settler.settle(source, context, rows, response));
    }

    <I> Mono<Void> giveUp(final EnrichmentSource<I, ?, ?, ?> source, final List<String> ids) {

        return ReactorFlow.toFlux(source.stillPending(ids))
            .map(source::idOf)
            .map(id -> new Rejection(id, Rejection.Reason.GAVE_UP, GAVE_UP))
            .collectList()
            .flatMap(rejections -> {

                if (rejections.isEmpty()) {

                    return Mono.empty();
                }
                return ReactorFlow.toMono(source.rejected(rejections));
            });
    }
}
