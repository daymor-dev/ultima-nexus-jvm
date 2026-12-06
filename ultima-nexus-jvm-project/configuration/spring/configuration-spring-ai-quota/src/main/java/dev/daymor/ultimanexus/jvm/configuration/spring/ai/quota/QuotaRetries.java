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

import java.time.Clock;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryAtException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiJobFailures;

/**
 * Turns a refused or failed AI call into the job contract's retry-at-instant request or reasoned failure.
 *
 * {@snippet :
 *
 * throw QuotaRetries.asRetryAt(refusal);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class QuotaRetries {

    private QuotaRetries() {

        // Not instantiable
    }

    /**
     * Maps a refusal to a retry at the instant the quota opens, keeping the refusal as its cause and naming the reason
     * ({@link AiJobFailures#QUOTA_EXHAUSTED_KEY}) a run reports.
     *
     * @param  refusal what the governed AI port refused with.
     * @return         the failure the job runtime should see.
     */
    static JobRetryAtException asRetryAt(final QuotaExhausted refusal) {

        return AiJobFailures.of(refusal, refusal.getMessage());
    }

    /**
     * Maps a failure of the AI provider (overloaded, rate limited, any other error) to the job failure that names its
     * reason and, when the provider said when, retries at that instant; the provider failure stays the cause.
     *
     * @param  failure what the AI port raised.
     * @return         the failure the job runtime should see.
     */
    static ReasonedJobException asReasoned(final AiClientException failure) {

        return AiJobFailures.of(failure, Clock.systemUTC());
    }
}
