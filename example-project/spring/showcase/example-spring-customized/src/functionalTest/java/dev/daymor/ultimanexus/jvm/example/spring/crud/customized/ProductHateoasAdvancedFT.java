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

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas.HateoasMediaTypes;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the richer HATEOAS surface of
 * {@link Product} ({@code @Queryable(filterable = true, hateoas = true)}
 * + {@code @Secured(writeRoles = "ADMIN")}) that the generated
 * {@code FTHateoasLinksTest} does not cover.
 *
 * <p>
 * The generated link suite asserts only the entity-level
 * {@code self} / {@code edit} / {@code _embedded} shape. This test
 * pins the entity-specific extras that need a hand-written body and
 * an authenticated ADMIN principal:
 * </p>
 * <ul>
 * <li>HAL-FORMS {@code _templates} write affordances (PUT / PATCH /
 * DELETE) attached to the self link under the
 * {@code application/prs.hal-forms+json} Accept type.</li>
 * <li>The {@code _links.search} URI-template the filterable
 * collection advertises.</li>
 * <li>The {@code _links.collection} rel back to the listing.</li>
 * <li>The HAL {@code page} metadata block on a total-count read.</li>
 * <li>Cursor-mode {@code _links.next} / {@code prev} navigation a
 * HAL client follows without decoding the opaque cursor token.</li>
 * </ul>
 *
 * <p>
 * Runs under {@code secured-with-roles} so the
 * {@link HeaderRoleSecurityTestConfig} chain authenticates the
 * {@code X-Test-Role: ADMIN} header — required for {@code canEdit()}
 * to emit the affordances.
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
class ProductHateoasAdvancedFT {

    /** Header carrying the active principal's role. */
    private static final String ROLES_HEADER = "X-Test-Role";

    /** Privileged role passing both the read rule and {@code canEdit()}. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** HTTP base path for the generated Product controller. */
    private static final String PRODUCTS_PATH = "/api/products";

    /** Single-resource path template. */
    private static final String PRODUCTS_BY_ID = PRODUCTS_PATH + "/{id}";

    /** Request-body key for the product name. */
    private static final String NAME_KEY = "name";

    /** Request-body key for the product price. */
    private static final String PRICE_KEY = "price";

    /** JSON-path for the HAL-FORMS PUT affordance. */
    private static final String UPDATE_TEMPLATE = "$._templates.updateProductModel.method";

    /** JSON-path for the HAL-FORMS DELETE affordance. */
    private static final String DELETE_TEMPLATE = "$._templates.deleteProductModel.method";

    /** JSON-path for the HAL search-link URI template. */
    private static final String SEARCH_HREF = "$._links.search.href";

    /** JSON-path for the HAL collection-link href. */
    private static final String COLLECTION_HREF = "$._links.collection.href";

    /** JSON-path for the HAL self-link href. */
    private static final String SELF_HREF = "$._links.self.href";

    /** JSON-path for the HAL page size metadata. */
    private static final String PAGE_SIZE = "$.page.size";

    /** JSON-path for the HAL embedded envelope. */
    private static final String EMBEDDED = "$._embedded";

    /** JSON-path for the cursor next-page href. */
    private static final String NEXT_HREF = "$._links.next.href";

    /** Cursor-mode collection URI: small page over the seeded set, stable sort. */
    private static final String CURSOR_URI = PRODUCTS_PATH + "?cursor=true&size=2&sort=name,asc";

    /** JSON-path for the offset first-page href. */
    private static final String FIRST_HREF = "$._links.first.href";

    /** JSON-path for the offset previous-page href. */
    private static final String PREV_HREF = "$._links.prev.href";

    /** JSON-path for the offset last-page href. */
    private static final String LAST_HREF = "$._links.last.href";

    /** The query naming the first offset page of two rows. */
    private static final String PAGE_ONE_QUERY = "?page=1&size=2";

    /** The query naming the second offset page of two rows. */
    private static final String PAGE_TWO_QUERY = "?page=2&size=2";

    /** Offset collection URI with totals, so the last-page link can be computed. */
    private static final String OFFSET_URI = PRODUCTS_PATH + "?total=true&size=2";

    /** Total-count collection URI exposing the HAL page block. */
    private static final String TOTAL_URI = PRODUCTS_PATH + "?total=true";

    /** Seed product price chosen so the domain invariant (price >= name length) holds. */
    private static final double SEED_PRICE = 99.99;

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to clean test data between scenarios. */
    @Autowired
    private EntityManagerFactory emf;

    @BeforeEach
    void cleanBefore() {

        truncateWidgets();
    }

    @AfterEach
    void cleanAfter() {

        truncateWidgets();
    }

    private void truncateWidgets() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createNativeQuery("truncate table product cascade").executeUpdate();
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldEmitHalFormsWriteAffordancesForAdminPrincipal() {

        final String id = createWidget("Parcel");

        client.get()
            .uri(PRODUCTS_BY_ID, id)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .header(HttpHeaders.ACCEPT, HateoasMediaTypes.HAL_FORMS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(SELF_HREF)
            .exists()
            .jsonPath(UPDATE_TEMPLATE)
            .isEqualTo("PUT")
            .jsonPath(DELETE_TEMPLATE)
            .isEqualTo("DELETE");
    }

    @Test
    void shouldAdvertiseSearchLinkOnFilterableCollection() {

        createWidget("Warehouse");

        client.get()
            .uri(PRODUCTS_PATH)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(SEARCH_HREF)
            .value((String href) -> assertThat(href).contains(PRODUCTS_PATH).contains("nameEq"));
    }

    @Test
    void shouldAdvertiseCollectionLinkOnSingleResource() {

        final String id = createWidget("Product");

        client.get()
            .uri(PRODUCTS_BY_ID, id)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(COLLECTION_HREF)
            .value((String href) -> assertThat(href).contains(PRODUCTS_PATH));
    }

    @Test
    void shouldExposeHalPageMetadataOnTotalCountRead() {

        createWidget("Cog");

        client.get()
            .uri(TOTAL_URI)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(EMBEDDED)
            .exists()
            .jsonPath(PAGE_SIZE)
            .exists();
    }

    @Test
    void shouldNumberOffsetPageLinksFromOneSoEachCanBeFollowed() {

        createWidget("Anvil");
        createWidget("Bellows");
        createWidget("Crucible");

        client.get()
            .uri(OFFSET_URI)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_HREF)
            .value((String href) -> assertThat(href).endsWith(PAGE_ONE_QUERY))
            .jsonPath(NEXT_HREF)
            .value((String href) -> assertThat(href).endsWith(PAGE_TWO_QUERY))
            .jsonPath(LAST_HREF)
            .value(
                (String href) -> assertThat(href).as("three rows at two a page end on page 2").endsWith(PAGE_TWO_QUERY))
            .jsonPath(PREV_HREF)
            .doesNotExist();

        client.get()
            .uri(PRODUCTS_PATH + PAGE_TWO_QUERY)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(PREV_HREF)
            .value((String href) -> assertThat(href).endsWith(PAGE_ONE_QUERY))
            .jsonPath(NEXT_HREF)
            .doesNotExist();
    }

    @Test
    void shouldNavigateCursorPagesViaNextLinkWithoutDecodingToken() {

        createWidget("Alpha");
        createWidget("Bravo");
        createWidget("Charlie");

        final String nextHref = readNextHref(CURSOR_URI);

        client.get()
            .uri(relativeUri(nextHref))
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content")
            .exists();
    }

    private String readNextHref(final String uri) {

        final byte[] body = client.get()
            .uri(uri)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(NEXT_HREF)
            .exists()
            .returnResult()
            .getResponseBody();
        final String json = new String(body, StandardCharsets.UTF_8);
        return hrefFrom(json);
    }

    private static String hrefFrom(final String json) {

        final int rel = json.indexOf("\"next\"");
        final int hrefKey = json.indexOf("\"href\"", rel);
        final int colon = json.indexOf(':', hrefKey);
        final int firstQuote = json.indexOf('"', colon);
        final int secondQuote = json.indexOf('"', firstQuote + 1);
        return json.substring(firstQuote + 1, secondQuote);
    }

    private static String relativeUri(final String absoluteHref) {

        final URI uri = URI.create(absoluteHref);
        final String path = uri.getRawPath();
        final String query = uri.getRawQuery();

        if (query == null) {

            return path;
        }
        return path + "?" + query;
    }

    private String createWidget(final String name) {

        final byte[] body = client.post()
            .uri(PRODUCTS_PATH)
            .header(ROLES_HEADER, ADMIN_ROLE)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, name, PRICE_KEY, SEED_PRICE))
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
