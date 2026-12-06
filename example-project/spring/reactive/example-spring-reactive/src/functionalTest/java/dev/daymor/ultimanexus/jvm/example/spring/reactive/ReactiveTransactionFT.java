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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveEventPublisherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging.SpringReactiveEventPublisher;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that a generated reactive write runs in ONE transaction with the statements beneath it, and that
 * reads hold no connection they do not need.
 *
 * <p>
 * Both failed before the reactive boundary kept the subscriber context. The transaction was opened above the
 * {@code Flow.Publisher} port and never reached the database client below it: the write auto-committed on a
 * second connection, so a failure after it left the row behind; and every read held an idle transaction while
 * its query waited for another connection, so as many concurrent reads as the pool has connections stopped
 * the application answering at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.r2dbc.pool.initial-size=1", "spring.r2dbc.pool.max-size=" + ReactiveTransactionFT.POOL_SIZE
})
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, ReactiveTransactionFT.FailingPublisherConfig.class
})
class ReactiveTransactionFT {

    /** A pool small enough that the concurrent requests certainly outnumber its connections. */
    static final int POOL_SIZE = 4;

    /** The voucher code whose creation event the test publisher refuses. */
    static final String ROLLBACK_CODE = "ROLLBACK-ME";

    /** Four requests per connection. */
    private static final int CONCURRENT_REQUESTS = POOL_SIZE * 4;

    /** Far longer than a healthy request needs, and far shorter than a deadlocked one waits. */
    private static final Duration ALL_ANSWERED = Duration.ofSeconds(30);

    /** Large enough that one page holds every voucher the suites sharing this database create. */
    private static final int PAGE_SIZE = 500;

    /** Types the codes read out of a page. */
    private static final ParameterizedTypeReference<List<String>> STRINGS = new ParameterizedTypeReference<>() {

    };

    /** The voucher collection. */
    private static final String VOUCHERS = "/api/vouchers";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    @DisplayName("Should roll the write back when a later step of the same write fails")
    void shouldRollTheWriteBackWhenLaterStepFails() {

        final String kept = uniqueCode();
        create(kept).expectStatus().is2xxSuccessful();

        create(ROLLBACK_CODE).expectStatus().is5xxServerError();

        // Both halves in one read: the kept voucher proves the listing sees rows at all, so the absence of
        // the refused one is a rollback and not an empty or unreadable page.
        assertThat(codes()).contains(kept).doesNotContain(ROLLBACK_CODE);
    }

    @Test
    @DisplayName("Should keep the created row when every step of the write succeeds")
    void shouldKeepTheRowWhenEveryStepSucceeds() {

        final String code = uniqueCode();

        create(code).expectStatus().is2xxSuccessful();

        assertThat(codes()).contains(code);
    }

    @Test
    @DisplayName("Should answer every request when more arrive at once than the pool has connections")
    void shouldAnswerEveryRequestWhenMoreArriveThanThePoolHolds() {

        final List<HttpStatusCode> statuses = Flux.range(0, CONCURRENT_REQUESTS)
            .flatMap(index -> Mono.fromCallable(() -> status(pathFor(index))).subscribeOn(Schedulers.boundedElastic()),
                CONCURRENT_REQUESTS)
            .collectList()
            .block(ALL_ANSWERED);

        assertThat(statuses).hasSize(CONCURRENT_REQUESTS).allMatch(HttpStatusCode::is2xxSuccessful);
    }

    private static String uniqueCode() {

        return "KEPT-" + System.nanoTime();
    }

    private WebTestClient.ResponseSpec create(final String code) {

        return webTestClient.post()
            .uri(VOUCHERS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("code", code, "balance", BigDecimal.ONE))
            .exchange();
    }

    private List<String> codes() {

        final List<String> codes = new ArrayList<>();

        webTestClient.get()
            .uri(VOUCHERS + "?size=" + PAGE_SIZE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*].code")
            .value(STRINGS, codes::addAll);
        return codes;
    }

    private HttpStatusCode status(final String path) {

        return webTestClient.get().uri(path).exchange().returnResult(String.class).getStatus();
    }

    // Alternates a count with a page, the two read shapes that each held a transaction open.
    private static String pathFor(final int index) {

        if (index % 2 == 0) {

            return VOUCHERS + "/count";
        }
        return VOUCHERS;
    }

    /**
     * Replaces the event publisher with one that refuses a single voucher's creation event, so a write
     * can be made to fail after its insert and the insert's fate observed.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class FailingPublisherConfig {

        @Bean
        ReactiveEventPublisherPort failingForOneVoucher(final ApplicationEventPublisher applicationEventPublisher) {

            return new FailingForOneVoucher(new SpringReactiveEventPublisher(applicationEventPublisher));
        }
    }

    /**
     * Publishes every event, except that it fails on the creation of the voucher the test marks.
     *
     * @param delegate the real publisher every other event goes to.
     */
    private record FailingForOneVoucher(ReactiveEventPublisherPort delegate) implements ReactiveEventPublisherPort {

        @Override
        public <E> Flow.Publisher<Void> publish(final EntityEvent<E> event) {

            if (event.entity() instanceof final VoucherEntity voucher && ROLLBACK_CODE.equals(voucher.getCode())) {

                return ReactorFlow.toFlow(Mono.error(new IllegalStateException("refused on purpose")));
            }
            return delegate.publish(event);
        }
    }
}
