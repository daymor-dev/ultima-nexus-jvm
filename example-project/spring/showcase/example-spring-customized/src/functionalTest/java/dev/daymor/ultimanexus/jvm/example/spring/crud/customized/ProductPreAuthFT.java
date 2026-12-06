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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.HeaderRoleSecurityTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving that a {@code @PreAuth} expression is
 * enforced, not merely emitted.
 *
 * <p>
 * {@link Product} restricts creation to {@code ADMIN} through its role
 * matrix and additionally refuses a suspended administrator through
 * {@code @PreAuth(save = "!hasRole('SUSPENDED')")}. A suspended
 * administrator holds {@code ADMIN}, so the route rule admits them: the
 * only thing that can answer {@code 403} is the generated
 * {@code @PreAuthorize}, evaluated by the method security the framework
 * enables on its own. The test configuration imported here supplies a
 * header-driven principal and no method-security configuration of its
 * own, so a pass is the framework's doing.
 * </p>
 *
 * <p>
 * The admitted administrator is asserted alongside the refused one: an
 * endpoint refusing every caller would pass the refusal on its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, HeaderRoleSecurityTestConfig.class
})
@ActiveProfiles("secured-with-roles")
class ProductPreAuthFT {

    /** Header name carrying the comma-separated role list. */
    private static final String ROLES_HEADER = "X-Test-Role";

    /** Generated single-resource collection endpoint. */
    private static final String PRODUCTS_PATH = "/api/products";

    /** An administrator in good standing. */
    private static final String ADMIN = "ADMIN";

    /** An administrator whose account is suspended. */
    private static final String SUSPENDED_ADMIN = "ADMIN,SUSPENDED";

    /** A name that satisfies validation and the domain invariant. */
    private static final String VALID_NAME = "Parcel";

    /** A price at least as long as {@link #VALID_NAME}, as the domain invariant requires. */
    private static final double VALID_PRICE = 99.99;

    /** A name the {@code @PreAuth} expressions refuse. */
    private static final String BANNED_NAME = "Banned";

    /** First HTTP 5xx status. */
    private static final int HTTP_SERVER_ERROR = 500;

    /** HTTP 403 Forbidden. */
    private static final int HTTP_FORBIDDEN = 403;

    /** The RestTestClient autowired into every test. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldReturn403WhenTheSaveExpressionRejectsAnAdministratorTheRouteRuleAdmits() {

        client.post()
            .uri(PRODUCTS_PATH)
            .header(ROLES_HEADER, SUSPENDED_ADMIN)
            .contentType(MediaType.APPLICATION_JSON)
            .body(product())
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_FORBIDDEN);
    }

    @Test
    void shouldCreateTheProductWhenTheSaveExpressionAdmitsTheAdministrator() {

        client.post()
            .uri(PRODUCTS_PATH)
            .header(ROLES_HEADER, ADMIN)
            .contentType(MediaType.APPLICATION_JSON)
            .body(product())
            .exchange()
            .expectStatus()
            .isCreated();
    }

    @Test
    void shouldReadTheRequestThroughTheDeprecatedRequestNameOnSave() {

        client.post()
            .uri(PRODUCTS_PATH)
            .header(ROLES_HEADER, ADMIN)
            .contentType(MediaType.APPLICATION_JSON)
            .body(bannedProduct())
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_FORBIDDEN);
    }

    @Test
    void shouldReadTheRequestAndTheIdentifierThroughTheCanonicalNamesOnUpdate() {

        client.put()
            .uri(PRODUCTS_PATH + "/" + UUID.randomUUID())
            .header(ROLES_HEADER, ADMIN)
            .contentType(MediaType.APPLICATION_JSON)
            .body(bannedProduct())
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_FORBIDDEN);
    }

    @Test
    void shouldNotRefuseAnUpdateWhoseBodyTheExpressionAdmits() {

        client.put()
            .uri(PRODUCTS_PATH + "/" + UUID.randomUUID())
            .header(ROLES_HEADER, ADMIN)
            .contentType(MediaType.APPLICATION_JSON)
            .body(product())
            .exchange()
            .expectStatus()
            .value(status -> assertThat(status).isNotEqualTo(HTTP_FORBIDDEN).isLessThan(HTTP_SERVER_ERROR));
    }

    private static Map<String, Object> bannedProduct() {

        return productNamed(BANNED_NAME);
    }

    private static Map<String, Object> product() {

        return productNamed(VALID_NAME);
    }

    private static Map<String, Object> productNamed(final String name) {

        return Map.of("name", name, "price", VALID_PRICE);
    }
}
