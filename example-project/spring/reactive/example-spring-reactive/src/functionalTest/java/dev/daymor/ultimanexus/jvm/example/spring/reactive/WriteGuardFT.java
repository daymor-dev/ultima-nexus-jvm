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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.writable.ReactiveWriteGuard;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a {@link ReactiveWriteGuard} bean vetoes generated reactive writes with a rule no declarative
 * constraint can state: here, that a voucher code is unique regardless of case, and that a locked voucher
 * cannot be deleted.
 *
 * <p>
 * Both rules read other rows, or the stored row, through the database — on the write's own chain, inside
 * its transaction — and refuse with {@code 422}. Each test asserts both halves: the refused write left
 * nothing behind, and the allowed one went through, so a guard that refused everything would fail too.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, WriteGuardFT.GuardConfig.class
})
class WriteGuardFT {

    /** The prefix of a voucher the delete guard protects. */
    static final String LOCKED_PREFIX = "LOCKED-";

    /** The voucher's code, as the request body and the query name it. */
    static final String CODE = "code";

    /** The voucher collection. */
    private static final String VOUCHERS = "/api/vouchers";

    /** Large enough that one page holds every voucher the suites sharing this database create. */
    private static final int PAGE_SIZE = 500;

    /** Types the codes read out of a page. */
    private static final ParameterizedTypeReference<List<String>> STRINGS = new ParameterizedTypeReference<>() {

    };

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
    @DisplayName("Should refuse a create whose code matches an existing one in another case")
    void shouldRefuseCreateWhenCodeDiffersOnlyInCase() {

        final String code = "GIFT-" + UUID.randomUUID();

        create(code).expectStatus().is2xxSuccessful();
        create(code.toLowerCase(Locale.ROOT)).expectStatus()
            .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
            .expectBody()
            .jsonPath("$.detail")
            .isEqualTo(GuardConfig.DUPLICATE_CODE);

        assertThat(codes()).contains(code).doesNotContain(code.toLowerCase(Locale.ROOT));
    }

    @Test
    @DisplayName("Should refuse deleting a locked voucher and delete an unlocked one")
    void shouldRefuseDeleteWhenVoucherIsLocked() {

        final String locked = LOCKED_PREFIX + UUID.randomUUID();
        final String open = "OPEN-" + UUID.randomUUID();
        final String lockedId = idOf(create(locked));
        final String openId = idOf(create(open));

        delete(lockedId).expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        delete(openId).expectStatus().is2xxSuccessful();

        assertThat(codes()).contains(locked).doesNotContain(open);
    }

    private WebTestClient.ResponseSpec create(final String code) {

        return webTestClient.post()
            .uri(VOUCHERS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(CODE, code, "balance", BigDecimal.ONE))
            .exchange();
    }

    private WebTestClient.ResponseSpec delete(final String id) {

        return webTestClient.delete().uri(VOUCHERS + "/" + id).exchange();
    }

    private static String idOf(final WebTestClient.ResponseSpec created) {

        final List<String> ids = new ArrayList<>();

        created.expectStatus().is2xxSuccessful().expectBody().jsonPath("$.id").value(String.class, ids::add);
        return ids.getFirst();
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

    /**
     * Declares the guard the way an application would: one bean, typed with the entity it guards.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class GuardConfig {

        /** The refusal a case-insensitive duplicate gets. */
        static final String DUPLICATE_CODE = "Another voucher already uses this code";

        /** The refusal a locked voucher's deletion gets. */
        static final String LOCKED = "A locked voucher cannot be deleted";

        @Bean
        ReactiveWriteGuard<UUID, VoucherEntity> voucherGuard(final DatabaseClient database) {

            return attempt -> ReactorFlow.toFlow(switch (attempt) {

                case WriteAttempt.Create(VoucherEntity voucher) -> refuseDuplicate(database, voucher);
                case WriteAttempt.Update(VoucherEntity voucher) -> refuseDuplicate(database, voucher);
                case WriteAttempt.Delete(UUID id) -> refuseLocked(database, id);
            });
        }

        private static Mono<Void> refuseDuplicate(final DatabaseClient database, final VoucherEntity voucher) {

            final UUID own = voucher.getId();
            final DatabaseClient.GenericExecuteSpec query = database
                .sql("SELECT count(*) FROM voucher WHERE lower(code) = lower(:code) AND id IS DISTINCT FROM :id")
                .bind(CODE, voucher.getCode());
            final DatabaseClient.GenericExecuteSpec bound;

            if (own == null) {

                bound = query.bindNull("id", UUID.class);
            } else {

                bound = query.bind("id", own);
            }
            return bound.map(row -> row.get(0, Long.class))
                .one()
                .flatMap(found -> refuseWhen(found > 0, DUPLICATE_CODE));
        }

        private static Mono<Void> refuseLocked(final DatabaseClient database, final UUID id) {

            return database.sql("SELECT code FROM voucher WHERE id = :id")
                .bind("id", id)
                .map(row -> row.get(0, String.class))
                .one()
                .flatMap(code -> refuseWhen(code.startsWith(LOCKED_PREFIX), LOCKED));
        }

        private static Mono<Void> refuseWhen(final boolean refused, final String message) {

            if (refused) {

                return Mono.error(new DomainInvariantException(message));
            }
            return Mono.empty();
        }
    }
}
