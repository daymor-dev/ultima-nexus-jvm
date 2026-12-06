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

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for full-text search on the reactive stack: the
 * generated {@code searchVectorMatches} filter reaches the R2DBC query
 * executor, which filters a populated table by the term instead of returning
 * every row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class MemoSearchFT {

    /** The base path the {@code Memo} entity is exposed at. */
    private static final String PATH = "/api/memos";

    /** The generated full-text filter parameter. */
    private static final String MATCHES = "?searchVectorMatches=";

    /** A page size large enough to hold every memo the tests create. */
    private static final String SIZE = "&size=100";

    /** A title carrying the searched word once. */
    private static final String ONE_MENTION = "rocket launch checklist";

    /** A title carrying the searched word three times. */
    private static final String THREE_MENTIONS = "rocket rocket rocket";

    /** An unrelated title the search must never return. */
    private static final String UNRELATED = "garden hose inventory";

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
    void shouldReturnOnlyMemosMatchingTheTermWhenFilteredByFullText() {

        create(ONE_MENTION);
        create(UNRELATED);
        create(THREE_MENTIONS);

        final List<MemoView> found = search("rocket");

        assertThat(found).extracting(MemoView::title).contains(ONE_MENTION, THREE_MENTIONS).doesNotContain(UNRELATED);
    }

    @Test
    void shouldReturnNothingWhenNoMemoMatchesTheTerm() {

        create(UNRELATED);

        assertThat(search("submarine")).isEmpty();
    }

    @Test
    void shouldPutTheBestMatchFirstWhenSortedBySearchRank() {

        create(ONE_MENTION);
        create(THREE_MENTIONS);

        final List<MemoView> found = webTestClient.get()
            .uri(PATH + MATCHES + "rocket&sort=_searchRank,desc" + SIZE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(MemoPage.class)
            .returnResult()
            .getResponseBody()
            .content();

        assertThat(found).first().extracting(MemoView::title).isEqualTo(THREE_MENTIONS);
    }

    private List<MemoView> search(final String term) {

        final MemoPage page = webTestClient.get()
            .uri(PATH + MATCHES + term + SIZE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(MemoPage.class)
            .returnResult()
            .getResponseBody();

        assertThat(page).isNotNull();
        return page.content();
    }

    private void create(final String title) {

        webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new MemoView(null, title))
            .exchange()
            .expectStatus()
            .isCreated();
    }

    /**
     * Minimal view of a {@code Memo} response body for the test client.
     *
     * @param id    The memo id (absent on create requests).
     * @param title The memo title.
     */
    private record MemoView(@Nullable UUID id, @Nullable String title) {}

    /**
     * The page envelope the list endpoint answers with.
     *
     * @param content The memos of the page.
     */
    private record MemoPage(List<MemoView> content) {}
}
