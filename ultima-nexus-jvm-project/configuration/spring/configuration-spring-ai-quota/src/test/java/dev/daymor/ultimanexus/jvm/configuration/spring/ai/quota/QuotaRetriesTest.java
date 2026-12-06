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

import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobFailures;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A failure of the AI provider thrown by an application's job handler reaches the job runtime with its reason, on the
 * blocking and the reactive handler alike.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class QuotaRetriesTest {

    /** The overload status of the provider. */
    private static final int OVERLOADED = 503;

    /** What the provider said. */
    private static final String HIGH_DEMAND = "high demand";

    /** The kind of the test jobs. */
    private static final String KIND = "track.transcribe";

    /** The bean name the container passes. */
    private static final String HANDLER = "handler";

    /** The moment of the job. */
    private static final Instant NOW = Instant.parse("2026-02-02T02:40:00Z");

    /** The wrapper under test, as the container applies it. */
    private final QuotaRetryJobHandlers processor = new QuotaRetryJobHandlers();

    /** The failure the handlers raise. */
    private final AiClientException outage
        = AiClientException.of("completion failed", OVERLOADED, null, new IllegalStateException(HIGH_DEMAND));

    private static Job job() {

        return new Job("job-1", JobRequest.of(KIND, "track-1", "file-1"), JobState.RUNNING, 1, null, NOW, NOW);
    }

    @Test
    void shouldNameTheReasonOfProviderOutageWhenTheBlockingHandlerThrowsIt() {

        final JobHandler handler = (JobHandler) processor.postProcessAfterInitialization(new JobHandler() {

            @Override
            public JobDefinition definition() {

                return JobDefinition.of(KIND);
            }

            @Override
            public void handle(final Job job) {

                throw outage;
            }
        }, HANDLER);

        assertThatThrownBy(() -> handler.handle(job())).isInstanceOf(ReasonedJobException.class)
            .hasCause(outage)
            .satisfies(failure -> assertThat(JobFailures.describe(failure))
                .startsWith("[ultima-nexus.run.failure.ai-provider-unavailable]")
                .contains(HIGH_DEMAND));
    }

    @Test
    void shouldNameTheReasonOfProviderOutageWhenTheReactiveHandlerSignalsIt() {

        final ReactiveJobHandler handler
            = (ReactiveJobHandler) processor.postProcessAfterInitialization(new ReactiveJobHandler() {

                @Override
                public JobDefinition definition() {

                    return JobDefinition.of(KIND);
                }

                @Override
                public Flow.Publisher<Void> handle(final Job job) {

                    return JdkFlowAdapter.publisherToFlowPublisher(Mono.<Void>error(outage));
                }
            }, HANDLER);

        assertThatThrownBy(() -> JdkFlowAdapter.flowPublisherToFlux(handler.handle(job())).blockLast())
            .isInstanceOf(ReasonedJobException.class)
            .hasCause(outage);
    }
}
