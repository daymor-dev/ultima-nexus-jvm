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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * What a stubbed reactive job store answers with.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StoreAnswers {

    private StoreAnswers() {

        // Not instantiable
    }

    /**
     * Returns a clock fixed at an instant, as every transition is stamped in
     * the tests.
     *
     * @param  now the instant.
     * @return     the fixed clock.
     */
    static Clock fixedAt(final Instant now) {

        return Clock.fixed(now, ZoneOffset.UTC);
    }

    /**
     * Answers that a transition was recorded.
     *
     * @return a publisher of {@code true}.
     */
    static Flow.Publisher<Boolean> recorded() {

        return ReactorFlow.toFlow(Mono.just(true));
    }

    /**
     * Answers that a bulk transition changed no row.
     *
     * @return a publisher of zero.
     */
    static Flow.Publisher<Long> noRows() {

        return ReactorFlow.toFlow(Mono.just(0L));
    }

    /**
     * Answers that a recovery touched no job.
     *
     * @return an empty publisher.
     */
    static Flow.Publisher<Job> noJobs() {

        return ReactorFlow.toFlow(Flux.<Job>empty());
    }

    /**
     * Answers a recovery with the given jobs.
     *
     * @param  jobs the recovered jobs.
     * @return      a publisher of the jobs.
     */
    static Flow.Publisher<Job> recovered(final Job... jobs) {

        return ReactorFlow.toFlow(Flux.just(jobs));
    }

    /**
     * Answers a claim with the given jobs.
     *
     * @param  claims the claimed jobs.
     * @return        a publisher of the claims.
     */
    static Flow.Publisher<JobClaim> claimed(final JobClaim... claims) {

        return ReactorFlow.toFlow(Flux.just(claims));
    }
}
