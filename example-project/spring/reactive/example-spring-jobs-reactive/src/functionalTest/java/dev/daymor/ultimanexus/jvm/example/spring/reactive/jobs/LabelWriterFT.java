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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for a background job that writes through a generated
 * service as a declared system actor.
 *
 * <p>
 * The job has no signed-in caller. It stores a label through the generated owned
 * service as the {@code labeler} actor, so the row is owned by {@code system:labeler}.
 * The same call with nobody acting stores the row with no owner, which is what the
 * actor changes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
// Nothing here is secured over HTTP, so the filter chain has no rule to enforce.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class LabelWriterFT {

    /** The state of a job that finished. */
    private static final String SUCCEEDED = "SUCCEEDED";

    /** How long the job may take to finish. */
    private static final Duration SETTLE_TIMEOUT = Duration.ofSeconds(30);

    /** How often the job is polled while waiting. */
    private static final Duration POLL = Duration.ofMillis(200);

    /** Reads the stored labels. */
    private static final String SELECT = "SELECT owner FROM label WHERE text = :text";

    /** The queue the label job is enqueued on. */
    @Autowired
    private ReactiveJobQueuePort jobQueue;

    /** The generated reactive label service. */
    @Autowired
    private LabelService labels;

    /** Reads the stored rows. */
    @Autowired
    private DatabaseClient databaseClient;

    @Test
    void shouldStoreTheLabelOwnedByTheActorWhenTheJobActsAsTheSystemActor() {

        final String text = "rock-" + System.nanoTime();
        ReactorFlow.toMono(jobQueue.enqueue(JobRequest.of(LabelWriter.KIND, text, text))).block();

        await().atMost(SETTLE_TIMEOUT)
            .pollInterval(POLL)
            .untilAsserted(() -> assertThat(stateOf(text)).isEqualTo(SUCCEEDED));
        final List<Map<String, Object>> rows
            = databaseClient.sql(SELECT).bind("text", text).fetch().all().collectList().block();

        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().get("owner")).isEqualTo("system:labeler");
    }

    @Test
    void shouldStoreTheLabelWithNoOwnerWhenNobodyActs() {

        final LabelEntity stored
            = ReactorFlow.toMono(labels.save(LabelEntity.builder().text("anonymous").build())).block();

        assertThat(stored).isNotNull();
        assertThat(stored.getOwner()).isNull();
    }

    private String stateOf(final String key) {

        final List<Job> jobs = ReactorFlow.toFlux(jobQueue.jobs(LabelWriter.KIND, key)).collectList().block();

        if (jobs == null || jobs.isEmpty()) {

            return "NONE";
        }
        return jobs.getFirst().state().name();
    }
}
