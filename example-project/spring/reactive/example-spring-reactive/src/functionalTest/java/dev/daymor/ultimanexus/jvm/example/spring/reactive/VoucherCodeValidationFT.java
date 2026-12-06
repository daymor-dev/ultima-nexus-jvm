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

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Proves a declared {@code @NotBlank} constraint is enforced on the reactive
 * REST surface: a voucher whose code is blank is refused with {@code 400}
 * naming the field, before anything is stored, and a voucher with a code is
 * still created.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class VoucherCodeValidationFT {

    /** The base path the {@code Voucher} entity is exposed at. */
    private static final String PATH = "/api/vouchers";

    /** The request key of a voucher's code. */
    private static final String CODE = "code";

    /** The request key of a voucher's balance. */
    private static final String BALANCE = "balance";

    /** A balance the table's check allows. */
    private static final int POSITIVE_BALANCE = 5;

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs: one @Secured entity locks the whole application. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldRefuseBlankCodeNamingTheField() {

        webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(CODE, " ", BALANCE, POSITIVE_BALANCE))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST)
            .expectBody()
            .jsonPath("$.errors[0].field")
            .isEqualTo(CODE);
    }

    @Test
    void shouldStoreVoucherWithCode() {

        webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(CODE, "VCH-CODED", BALANCE, POSITIVE_BALANCE))
            .exchange()
            .expectStatus()
            .isCreated();
    }
}
