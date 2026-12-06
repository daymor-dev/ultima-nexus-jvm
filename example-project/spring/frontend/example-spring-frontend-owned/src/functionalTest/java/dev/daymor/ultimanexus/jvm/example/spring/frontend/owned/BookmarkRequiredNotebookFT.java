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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.owned;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the generated htmx form of an entity whose to-one relationship is not {@code @Nullable} asks for a choice:
 * the picker is marked required for the browser, and a submission that names no notebook is refused and stores
 * nothing.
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
class BookmarkRequiredNotebookFT {

    /** The generated JSON collection endpoint of the notebooks. */
    private static final String NOTEBOOKS_API = "/api/notebooks";

    /** The generated htmx list. */
    private static final String UI = "/ui/bookmarks";

    /** The generated htmx form path. */
    private static final String FORM = UI + "/form";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The viewer's subject. */
    private static final String VIEWER = "required-alice";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** How much of a random identifier makes an address unique to one case. */
    private static final int SUFFIX_LENGTH = 8;

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldMarkTheNotebookPickerRequiredForTheBrowser() {

        assertThat(html(FORM)).containsPattern("<select[^>]*name=\"notebook\"[^>]*required=\"required\"");
    }

    @Test
    void shouldRefuseBookmarkWithoutNotebookAndStoreNothing() {

        final String url = unique("https://example.com/none");

        post(formBody(url, "")).expectStatus().is4xxClientError();

        assertThat(html(UI)).doesNotContain(url);
    }

    @Test
    void shouldStoreTheBookmarkInTheChosenNotebook() {

        final String notebook = createNotebook(unique("Reading"));
        final String url = unique("https://example.com/kept");

        post(formBody(url, notebook)).expectStatus().is3xxRedirection();

        assertThat(html(UI)).contains(url);
    }

    private static String formBody(final String url, final String notebook) {

        return "url=" + url + "&notebook=" + notebook;
    }

    private RestTestClient.ResponseSpec post(final String form) {

        return alice().post().uri(UI).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).exchange();
    }

    private String html(final String path) {

        final String body = alice().get()
            .uri(path)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("a rendered page answers HTML").isNotNull();

        return body.replaceAll("\\s+", " ");
    }

    private String createNotebook(final String title) {

        final Map<String,
            Object> created = alice().post()
                .uri(NOTEBOOKS_API)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", title))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created notebook answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    // The bookmarks and notebooks share one database across the suite, so every value is made unique to its case.
    private static String unique(final String value) {

        return value + '-' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }

    private RestTestClient alice() {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(VIEWER, USER))
            .build();
    }
}
