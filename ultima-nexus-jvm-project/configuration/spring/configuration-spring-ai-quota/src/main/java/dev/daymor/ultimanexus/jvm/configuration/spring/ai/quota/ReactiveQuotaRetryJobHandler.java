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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.time.Instant;
import java.util.concurrent.Flow;

import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;

/**
 * Lets a reactive job handler signal {@code QuotaExhausted}: the job is retried at the instant the quota opens.
 *
 * <p>
 * The attempt that was refused still counts against the kind's attempt budget, exactly as for a
 * {@code JobRetryAtException} signalled by hand.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveJobHandler handler = new ReactiveQuotaRetryJobHandler(transcribeHandler);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveQuotaRetryJobHandler implements ReactiveJobHandler {

    /** The application's handler. */
    private final ReactiveJobHandler delegate;

    ReactiveQuotaRetryJobHandler(final ReactiveJobHandler handler) {

        this.delegate = handler;
    }

    @Override
    public JobDefinition definition() {

        return delegate.definition();
    }

    @Override
    public Flow.Publisher<Void> handle(final Job job) {

        final Flux<Void> attempt = Flux.defer(() -> JdkFlowAdapter.flowPublisherToFlux(delegate.handle(job)));

        return JdkFlowAdapter.publisherToFlowPublisher(attempt.onErrorMap(QuotaExhausted.class, QuotaRetries::asRetryAt)
            .onErrorMap(AiClientException.class, QuotaRetries::asReasoned));
    }

    @Override
    public Flow.Publisher<Void> onRetry(final Job job, final String reason, final Instant retryAt) {

        return delegate.onRetry(job, reason, retryAt);
    }

    @Override
    public Flow.Publisher<Void> onGiveUp(final Job job, final String reason) {

        return delegate.onGiveUp(job, reason);
    }
}
