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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Proves that the business-key lookup of an owned entity is narrowed as the lookup by id is.
 *
 * <p>
 * {@code GET /by-business-key/{code}} is a second way of naming one row. Two callers hold the same role and differ
 * only in subject, so only the owner scope can tell them apart: the owner reads the coupon by its code, the other
 * caller gets {@code 404} exactly as for a code no coupon carries, and a shared coupon is read by both, which shows
 * the lookup applies the read scope rather than refusing every caller but the owner.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class CouponBusinessKeyOwnershipFT {

    /** The generated collection endpoint for the owned entity. */
    private static final String COUPONS = "/api/coupons";

    /** The generated business-key lookup under the collection endpoint. */
    private static final String BY_CODE = COUPONS + "/by-business-key/";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The role permitted to write a row no subject owns. */
    private static final String ADMIN = "ADMIN";

    /** The owner's subject. */
    private static final String ALICE = "coupon-alice";

    /** The other caller's subject, who must not reach Alice's coupon by its code. */
    private static final String BOB = "coupon-bob";

    /** The administrator's subject. */
    private static final String ADMINISTRATOR = "coupon-admin";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The JSON path holding the coupon code. */
    private static final String CODE_PATH = "$.code";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    // The natural-id lookup took no predicate, so knowing or guessing a code read another subject's row.
    @Test
    void shouldAnswerNotFoundWhenAnotherSubjectLooksOwnedCouponUpByItsCode() {

        // Arrange
        final String code = OwnershipFtHttp.unique("ALICE-");
        create(clientFor(ALICE, USER), code);

        // Act / Assert
        clientFor(BOB, USER).get().uri(BY_CODE + code).exchange().expectStatus().isNotFound();
    }

    // The refusal must come from the scope, not from a lookup that finds nothing for anybody.
    @Test
    void shouldReadOwnCouponByItsCode() {

        // Arrange
        final String code = OwnershipFtHttp.unique("MINE-");
        create(clientFor(ALICE, USER), code);

        // Act / Assert
        clientFor(ALICE, USER).get()
            .uri(BY_CODE + code)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(CODE_PATH)
            .isEqualTo(code);
    }

    // A shared row is in every caller's read scope: the lookup narrows to the read scope, as by id.
    @Test
    void shouldReadSharedCouponByItsCodeAsAnyCaller() {

        // Arrange
        final String code = OwnershipFtHttp.unique("SHARED-");
        create(clientFor(ADMINISTRATOR, ADMIN, USER), code);

        // Act / Assert
        clientFor(BOB, USER).get()
            .uri(BY_CODE + code)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(CODE_PATH)
            .isEqualTo(code);
    }

    // Another subject's code and a code nobody holds must be indistinguishable, or the lookup enumerates codes.
    @Test
    void shouldAnswerNotFoundWhenNoCouponCarriesTheCode() {

        clientFor(ALICE, USER).get()
            .uri(BY_CODE + OwnershipFtHttp.unique("NONE-"))
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    private static void create(final RestTestClient caller, final String code) {

        caller.post()
            .uri(COUPONS)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"code\":\"%s\",\"title\":\"Ten percent off\"}".formatted(code))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}
