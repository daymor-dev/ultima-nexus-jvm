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

package dev.daymor.ultimanexus.jvm.example.spring.crud.statemachine;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves over HTTP that a generated transition is a compare-and-set on the servlet stack: many callers drive
 * the same event on the same order at once, exactly one of them moves it, and the others are refused with
 * {@code 409 Conflict}. The one that moved it left exactly one history row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class OrderConcurrentTransitionFT {

    /** The orders collection. */
    private static final String ORDERS = "/api/orders";

    /** The status of the caller that moved the order. */
    private static final int HTTP_OK = 200;

    /** The status of a caller that lost the race. */
    private static final int HTTP_CONFLICT = 409;

    /** How many callers race for the same transition. */
    private static final int CALLERS = 8;

    /** How long the race may take. */
    private static final int TIMEOUT_SECONDS = 60;

    /** The randomly assigned server port. */
    @LocalServerPort
    private int port;

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Reads the history rows directly. */
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void shouldLetExactlyOneOfManyConcurrentCallersDriveTheSameTransition()
        throws ExecutionException, InterruptedException, TimeoutException {

        final String id = create("ORD-RACE");

        final List<Integer> statuses = race(id, "submit");

        assertThat(statuses).filteredOn(status -> status == HTTP_OK).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == HTTP_CONFLICT).hasSize(CALLERS - 1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM transition_history WHERE entity_id = ?", Long.class, id))
            .isEqualTo(1L);
        client.get().uri(ORDERS + '/' + id).exchange().expectBody().jsonPath("$.status").isEqualTo("SUBMITTED");
    }

    private String create(final String reference) {

        final Map<String,
            Object> created = client.post()
                .uri(ORDERS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"reference\":\"" + reference + "\",\"status\":\"DRAFT\",\"paid\":true}")
                .exchange()
                .expectStatus()
                .isCreated()
                .returnResult(new ParameterizedTypeReference<Map<String, Object>>() {

                })
                .getResponseBody();
        return String.valueOf(created.get("id"));
    }

    private List<Integer> race(final String id, final String event)
        throws ExecutionException, InterruptedException, TimeoutException {

        final CountDownLatch start = new CountDownLatch(1);
        final List<CompletableFuture<Integer>> calls = new ArrayList<>();

        try (HttpClient http = HttpClient.newHttpClient();
            ExecutorService pool = Executors.newFixedThreadPool(CALLERS)) {

            for (int caller = 0; caller < CALLERS; caller++) {

                calls.add(CompletableFuture.supplyAsync(() -> post(http, id, event, start), pool));
            }
            start.countDown();
            final List<Integer> statuses = new ArrayList<>();

            for (final CompletableFuture<Integer> call: calls) {

                statuses.add(call.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            }
            return statuses;
        }
    }

    private int post(final HttpClient http, final String id, final String event, final CountDownLatch start) {

        try {

            start.await();
            final HttpRequest request
                = HttpRequest.newBuilder(URI.create("http://localhost:" + port + ORDERS + '/' + id + '/' + event))
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (final IOException e) {

            throw new IllegalStateException(e);
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
