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

import java.nio.charset.StandardCharsets;
import java.util.Map;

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

/**
 * Functional test pinning HATEOAS link suppression by
 * authorisation on {@link Product} (which carries
 * {@code @Queryable(hateoas = true)} + {@code @Secured(writeRoles = "ADMIN")}).
 *
 * <p>
 * The generated {@code ProductLinkBuilder} carries a
 * {@code canEdit()} helper consulted by the generated
 * controller weave at every site that emits an
 * {@code _links.edit} entry or attaches PUT/PATCH/DELETE
 * affordances to the {@code _links.self} entry. The helper
 * returns {@code true} only when the current principal holds
 * a role from the configured write- or delete-role union
 * (here, {@code ADMIN}). Principals lacking the role see
 * the same response shape but without the mutation-side
 * link or affordances, so HAL/HAL-FORMS clients render only
 * the read affordances they may actually exercise.
 * </p>
 *
 * <p>
 * Reads themselves are still authorised via the URL-layer
 * rule contributed by {@code ProductEntitySecurityContribution} —
 * empty {@code readRoles} maps to {@code .authenticated()},
 * so every test runs with a populated
 * {@code X-Test-Role} header. The {@code USER} role is
 * authenticated (passes the read rule) but lacks
 * {@code ADMIN} (fails the {@code canEdit()} guard); the
 * {@code ADMIN} role passes both.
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
class ProductHateoasSecurityFT {

    /** Header name carrying the comma-separated role list. */
    private static final String ROLES_HEADER = "X-Test-Role";

    /** Privileged role: passes both the URL-layer write rule and the {@code canEdit()} guard. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** Non-privileged role: passes the read rule but fails the {@code canEdit()} guard. */
    private static final String USER_ROLE = "USER";

    /** HTTP base path for the generated Product controller. */
    private static final String PRODUCTS_PATH = "/api/products";

    /** Single-resource path template. */
    private static final String PRODUCTS_BY_ID = PRODUCTS_PATH + "/{id}";

    /** Request-body key for the product name. */
    private static final String NAME_KEY = "name";

    /** Request-body key for the product price. */
    private static final String PRICE_KEY = "price";

    /** JSON-path for the IANA self relation href. */
    private static final String SELF_LINK_HREF = "$._links.self.href";

    /** JSON-path for the IANA edit relation href. */
    private static final String EDIT_LINK_HREF = "$._links.edit.href";

    /** Initial product name. */
    private static final String INITIAL_NAME = "Parcel";

    /** Initial product price chosen so the domain invariant (price >= name length) holds. */
    private static final double INITIAL_PRICE = 99.99;

    /** Pre-bound web client. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldExposeEditLinkToAdminPrincipal() {

        final String id = createWidgetAsAdmin();

        client.get()
            .uri(PRODUCTS_BY_ID, id)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(SELF_LINK_HREF)
            .exists()
            .jsonPath(EDIT_LINK_HREF)
            .exists();
    }

    @Test
    void shouldSuppressEditLinkForUserPrincipalLackingWriteRole() {

        final String id = createWidgetAsAdmin();

        client.get()
            .uri(PRODUCTS_BY_ID, id)
            .header(ROLES_HEADER, USER_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(SELF_LINK_HREF)
            .exists()
            .jsonPath(EDIT_LINK_HREF)
            .doesNotExist();
    }

    private String createWidgetAsAdmin() {

        final byte[] body = client.post()
            .uri(PRODUCTS_PATH)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, INITIAL_NAME, PRICE_KEY, INITIAL_PRICE))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseBody();
        return idFrom(new String(body, StandardCharsets.UTF_8));
    }

    private static String idFrom(final String json) {

        final int keyIndex = json.indexOf("\"id\"");
        final int colon = json.indexOf(':', keyIndex);
        final int firstQuote = json.indexOf('"', colon);
        final int secondQuote = json.indexOf('"', firstQuote + 1);
        return json.substring(firstQuote + 1, secondQuote);
    }
}
