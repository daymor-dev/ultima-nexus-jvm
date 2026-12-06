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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.HeaderRoleSecurityTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * Cross-feature crack-hunt pinning the interaction of
 * {@code @Secured(writeRoles = "ADMIN")} on {@link Product} with
 * three cross-cutting features under the framework's HTTP-layer
 * URL-authorisation model.
 * <ul>
 * <li><b>Bulk per-request authorisation</b> — a bulk
 * {@code SAVE_ALL} envelope from a non-{@code ADMIN} principal is
 * rejected with HTTP 403 by the URL-based rule contributed by the
 * generated {@code ProductEntitySecurityContribution} bean. The
 * rule applies uniformly to every write verb under
 * {@code /products/**}, so bulk, single-resource, conditional,
 * and projected endpoints all enforce the same role decision at
 * the filter-chain layer.</li>
 * <li><b>Conditional request vs auth ordering</b> — a write
 * carrying a stale {@code If-Match} from a non-{@code ADMIN}
 * principal returns HTTP 403, not HTTP 412. URL-based auth runs
 * <em>before</em> the framework's
 * {@code ConditionalRequestSupport.checkPrecondition(...)}, so
 * the principal sees the auth result rather than information
 * about the resource's ETag state (which would leak).</li>
 * <li><b>Validation vs auth ordering</b> — a save with a body
 * that fails bean validation AND a non-{@code ADMIN} principal
 * returns HTTP 403, not HTTP 400. URL-based auth runs in the
 * security filter chain BEFORE Spring MVC's
 * {@code HandlerAdapter} parses the request body or runs
 * {@code @Valid}, so an unauthorised caller cannot probe the
 * validation surface to map server-side constraints.</li>
 * </ul>
 *
 * <p>
 * The test runs under the {@code secured} profile with an
 * imported {@link HeaderRoleSecurityTestConfig} that supplies its own
 * {@code SecurityFilterChain} (replacing the framework's
 * back-off-friendly default); method security for {@code @PreAuth}
 * SpEL slots comes from the framework's own auto-configuration. The
 * principal is switched per request via the
 * {@code X-Test-Role} header consumed by
 * {@code HeaderRolePrincipalFilter}.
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
class ProductSecurityCrossFeatureFT {

    /** Header name carrying the comma-separated role list. */
    private static final String ROLES_HEADER = "X-Test-Role";

    /** Non-privileged role used to prove the 403 path. */
    private static final String USER_ROLE = "USER";

    /** Generated bulk endpoint for Product. */
    private static final String PRODUCTS_BULK_PATH = "/api/products/bulk";

    /** Generated single-resource collection endpoint. */
    private static final String PRODUCTS_PATH = "/api/products";

    /** Single-resource path template (write-side). */
    private static final String PRODUCTS_BY_ID = "/api/products/00000000-0000-0000-0000-000000000000";

    /** Body key for the bulk items envelope. */
    private static final String ITEMS_KEY = "items";

    /** Product name request-body key. */
    private static final String NAME_KEY = "name";

    /** Product price request-body key. */
    private static final String PRICE_KEY = "price";

    /** A name that always satisfies validation + domain invariant. */
    private static final String VALID_NAME = "Parcel";

    /** Price chosen so the domain invariant (price ≥ name length) holds for {@link #VALID_NAME}. */
    private static final double VALID_PRICE = 99.99;

    /** A blank name that fails the {@code @NotBlank} constraint. */
    private static final String INVALID_NAME = "";

    /** A non-positive price that fails the {@code @Positive} constraint. */
    private static final double INVALID_PRICE = -1.0;

    /** A weak ETag value that will not match anything — used to provoke a precondition mismatch. */
    private static final String STALE_ETAG = "\"stale\"";

    /** HTTP 403 Forbidden. */
    private static final int HTTP_FORBIDDEN = 403;

    /** The RestTestClient autowired into every test. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldReturn403WhenBulkSaveAllInvokedByNonAdminPrincipal() {

        client.post()
            .uri(PRODUCTS_BULK_PATH)
            .header(ROLES_HEADER, USER_ROLE)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(ITEMS_KEY, List.of(validWidget())))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_FORBIDDEN);
    }

    @Test
    void shouldReturn403WhenConditionalUpdateInvokedByNonAdminPrincipalWithStaleEtag() {

        client.put()
            .uri(PRODUCTS_BY_ID)
            .header(ROLES_HEADER, USER_ROLE)
            .header(HttpHeaders.IF_MATCH, STALE_ETAG)
            .contentType(MediaType.APPLICATION_JSON)
            .body(validWidget())
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_FORBIDDEN);
    }

    @Test
    void shouldReturn403WhenSaveInvokedByNonAdminPrincipalWithInvalidBody() {

        client.post()
            .uri(PRODUCTS_PATH)
            .header(ROLES_HEADER, USER_ROLE)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, INVALID_NAME, PRICE_KEY, INVALID_PRICE))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_FORBIDDEN);
    }

    private static Map<String, Object> validWidget() {

        return Map.of(NAME_KEY, VALID_NAME, PRICE_KEY, VALID_PRICE);
    }
}
