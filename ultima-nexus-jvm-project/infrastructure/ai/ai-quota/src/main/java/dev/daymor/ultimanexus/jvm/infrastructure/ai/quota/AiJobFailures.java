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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Clock;
import java.time.Instant;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryAtException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunFailure;

/**
 * Turns what an AI call raised into the failure a background job reports: a reason key a run can show, a short
 * sanitized sentence, and the instant to retry at when the provider or the quota said when.
 *
 * <p>
 * Used by the enrichment and the embedding batches, so a batch that waits to retry or is given up tells a screen
 * <em>why</em> (the provider is overloaded, rate limits, answered an error, or the quota is spent) instead of a bare
 * "failed". The sentence holds fixed words and, for an outage or a rate limit, what the provider said about itself
 * with its secrets removed; for any other provider error only the status.
 * </p>
 *
 * {@snippet :
 *
 * Mono<AiResponse<Tags>> answer = ai.complete(prompt, Tags.class)
 *     .onErrorMap(AiClientException.class, failure -> AiJobFailures.of(failure, clock));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReasonedJobException
 * @see    JobRetryAtException
 * @since  0.9.0
 */
public final class AiJobFailures {

    /** The reason key of a spent quota. */
    public static final String QUOTA_EXHAUSTED_KEY = RunFailure.KEY_PREFIX + "ai-quota-exhausted";

    /** What is said when the provider is overloaded or down. */
    private static final String OUTAGE = "The AI provider is overloaded or unavailable";

    private AiJobFailures() {

        // Not instantiable
    }

    /**
     * Maps a failure of the AI provider.
     *
     * <p>
     * A provider that is overloaded or rate limits and gave a wait is retried at that instant; any other failure is
     * retried on the job kind's backoff. Both carry the reason key of the failure's code.
     * </p>
     *
     * {@snippet :
     *
     * Throwable failure = AiJobFailures.of(providerFailure, Clock.systemUTC());
     * }
     *
     * @param  failure the typed failure the AI port raised.
     * @param  clock   the clock the provider's wait is added to.
     * @return         the job failure, with the provider failure as its cause.
     */
    public static ReasonedJobException of(final AiClientException failure, final Clock clock) {

        final String key = RunFailure.KEY_PREFIX + failure.failureCode().replace('_', '-');
        final String sentence = sentenceOf(failure);

        if ((failure.isRateLimited() || failure.isUnavailable()) && failure.retryAfter().isPresent()) {

            final Instant at = clock.instant().plus(failure.retryAfter().get());

            return new JobRetryAtException(sentence, at, key, failure);
        }
        return new ReasonedJobException(key, sentence, failure);
    }

    /**
     * Maps a spent quota to a retry at the instant it opens.
     *
     * {@snippet :
     *
     * Throwable failure = AiJobFailures.of(refusal, "The AI quota is spent.");
     * }
     *
     * @param  refusal  the refusal a governed port raised.
     * @param  sentence the sentence that says what is spent.
     * @return          the job failure, retried when the quota resumes.
     */
    public static JobRetryAtException of(final QuotaExhausted refusal, final String sentence) {

        return new JobRetryAtException(sentence, refusal.resumeAt(), QUOTA_EXHAUSTED_KEY, refusal);
    }

    private static String sentenceOf(final AiClientException failure) {

        final String status;

        if (failure.status() == AiClientException.UNKNOWN_STATUS) {

            status = "";
        } else {

            status = " (HTTP " + failure.status() + ")";
        }
        final String detail = failure.detail();
        final String sentence;

        if (failure.isUnavailable() && !detail.isEmpty()) {

            sentence = OUTAGE + status + ": " + detail;
        } else if (failure.isUnavailable()) {

            sentence = OUTAGE + status + ".";
        } else if (failure.isRateLimited()) {

            sentence = "The AI provider is limiting requests" + status + ".";
        } else {

            sentence = "The AI provider failed" + status + ".";
        }
        return sentence;
    }
}
