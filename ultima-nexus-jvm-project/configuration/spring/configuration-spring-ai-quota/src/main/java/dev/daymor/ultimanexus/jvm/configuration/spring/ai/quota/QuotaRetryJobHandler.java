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

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;

/**
 * Lets a blocking job handler propagate {@code QuotaExhausted}: the job is retried at the instant the quota opens.
 *
 * <p>
 * The attempt that was refused still counts against the kind's attempt budget, exactly as for a
 * {@code JobRetryAtException} thrown by hand.
 * </p>
 *
 * {@snippet :
 *
 * JobHandler handler = new QuotaRetryJobHandler(transcribeHandler);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class QuotaRetryJobHandler implements JobHandler {

    /** The application's handler. */
    private final JobHandler delegate;

    QuotaRetryJobHandler(final JobHandler handler) {

        this.delegate = handler;
    }

    @Override
    public JobDefinition definition() {

        return delegate.definition();
    }

    @Override
    public void handle(final Job job) {

        try {

            delegate.handle(job);
        } catch (final QuotaExhausted refusal) {

            throw QuotaRetries.asRetryAt(refusal);
        } catch (final AiClientException failure) {

            throw QuotaRetries.asReasoned(failure);
        }
    }

    @Override
    public void onRetry(final Job job, final String reason, final Instant retryAt) {

        delegate.onRetry(job, reason, retryAt);
    }

    @Override
    public void onGiveUp(final Job job, final String reason) {

        delegate.onGiveUp(job, reason);
    }
}
