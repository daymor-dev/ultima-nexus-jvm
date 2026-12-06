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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The typed client reads a run from the route of its kind and follows it with a bounded wait.
 */
@DisplayName("RunProgressClient")
class RunProgressClientTest {

    /** The status of an answer with a body. */
    private static final int OK = 200;

    /** The name of the source. */
    private static final String NAME = "tracks";

    /** The reads after which the fake run is done. */
    private static final int READS_UNTIL_DONE = 3;

    /** The longest the test follows a run that never ends, in milliseconds. */
    private static final long SHORT_WAIT = 700;

    /** The most reads that wait allows at the fastest poll. */
    private static final int MOST_READS = 4;

    /** The logical service. */
    private static final String SERVICE = "api";

    /** When the runs of the tests started. */
    private static final Instant START = Instant.parse("2026-11-18T10:00:00Z");

    /** The run followed. */
    private static final RunRef RUN = RunRef.of(new RunHandle(RunHandle.ENRICHMENT, NAME, START, 2));

    /** The first report, running. */
    private static final RunReport RUNNING = report(RunState.RUNNING, null);

    /** The last report, done. */
    private static final RunReport DONE = report(RunState.DONE, START.plusSeconds(2));

    private static RunReport report(final RunState state, final Instant finished) {

        final RunProgress progress
            = new RunProgress(state, new RunCount(2, 0, 0), new RunCount(4, 0, 0), START, finished);

        return RunReport.of(RUN, progress, null, START.plusSeconds(1));
    }

    @Test
    @DisplayName("should read the run from the route of its kind")
    void shouldReadTheRunFromTheRouteOfItsKind() {

        final List<ClientRequest> sent = new ArrayList<>();
        final RunProgressClient client = new RunProgressClient(request -> {

            sent.add(request);
            return ClientResponse.of(OK, RUNNING);
        }, SERVICE);

        assertThat(client.read(RUN)).isEqualTo(RUNNING);
        assertThat(sent.getFirst().method()).isEqualTo(ClientMethod.GET);
        assertThat(sent.getFirst().pathTemplate()).isEqualTo("/admin/enrichment/{name}/runs/{id}");
        assertThat(sent.getFirst().pathVariables()).containsEntry("name", NAME).containsEntry("id", RUN.id());
        assertThat(sent.getFirst().responseType()).isEqualTo(RunReport.class);
    }

    @Test
    @DisplayName("should use the group of each kind and the configured admin path")
    void shouldUseTheGroupOfEachKind() {

        final List<String> paths = new ArrayList<>();
        final RunProgressClient client = new RunProgressClient(request -> {

            paths.add(request.pathTemplate());
            return ClientResponse.of(OK, DONE);
        }, SERVICE, "/api/admin");

        client.read(RunRef.of(new RunHandle(RunHandle.EMBEDDING, "docs", START, 1)));
        client.read(RunRef.of(new RunHandle(RunHandle.SCHEDULE, "nightly", START, 0)));

        assertThat(paths).containsExactly("/api/admin/embeddings/{name}/runs/{id}",
            "/api/admin/schedules/{name}/runs/{id}");
    }

    @Test
    @DisplayName("should poll until the run ends")
    void shouldPollUntilTheRunEnds() {

        final AtomicInteger reads = new AtomicInteger();
        final RunProgressClient client = new RunProgressClient(request -> {

            if (reads.incrementAndGet() < READS_UNTIL_DONE) {

                return ClientResponse.of(OK, RUNNING);
            }
            return ClientResponse.of(OK, DONE);
        }, SERVICE);

        final RunReport last = client.await(RUN, Duration.ofMillis(1), Duration.ofSeconds(10));

        assertThat(last.state()).isEqualTo(RunState.DONE);
        assertThat(reads).hasValue(READS_UNTIL_DONE);
    }

    @Test
    @DisplayName("should give up following a run that outlasts the time it may be followed")
    void shouldStopFollowingWhenTheTimeIsSpent() {

        final AtomicInteger reads = new AtomicInteger();
        final RunProgressClient client = new RunProgressClient(request -> {

            reads.incrementAndGet();
            return ClientResponse.of(OK, RUNNING);
        }, SERVICE);

        final RunReport last = client.await(RUN, Duration.ofMillis(1), Duration.ofMillis(SHORT_WAIT));

        assertThat(last.state()).isEqualTo(RunState.RUNNING);
        assertThat(reads.get()).as("never faster than every 200 ms").isBetween(2, MOST_READS);
    }

    @Test
    @DisplayName("should refuse a server that answers no body and a kind it does not know")
    void shouldRefuseAnswerWithNoBodyAndUnknownKind() {

        final RunProgressClient client = new RunProgressClient(request -> ClientResponse.of(OK, null), SERVICE);

        assertThatThrownBy(() -> client.read(RUN)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> client.read(new RunRef("x", "OTHER", NAME)))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
