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

package dev.daymor.ultimanexus.jvm.test.functional.spring.frontend;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.util.HtmlUtils;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for a declared {@code @GeneratePage}, rendered by the
 * generated htmx controller of a running application.
 *
 * <p>
 * A declared page binds to no entity of its own, so there is nothing to create
 * or edit: what the page must prove is that its route answers and that the
 * response carries what the declaration says — the title as the document title,
 * every heading and paragraph block, and, for a dashboard, one section per
 * embedded entity. {@link #getBasePath()} is the page's htmx route. Each value is
 * compared with the HTML entities of the response decoded, so a declared text
 * carrying a quote or an ampersand is matched as written.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class LandingPageFrontendFT implements FTPageHtmxTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/ui/welcome";
 *     }
 *
 *     @Override
 *     public String getPageTitle() {
 *
 *         return "Welcome";
 *     }
 *
 *     @Override
 *     public List<String> getPageTexts() {
 *
 *         return List.of("Welcome", "A standalone page declared entirely by annotation.");
 *     }
 *
 *     @Override
 *     public int getEmbeddedEntityCount() {
 *
 *         return 0;
 *     }
 *
 *     // ... getClient()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTPageHtmxTest extends FTTestBase {

    /** HTTP 200 OK. */
    int PAGE_STATUS_OK = 200;

    /** Captures the document title the framework's layout renders from the page title. */
    Pattern DOCUMENT_TITLE = Pattern.compile("<title>(.*?)</title>", Pattern.DOTALL);

    /** The element the framework's dashboard template renders once per embedded entity. */
    Pattern DASHBOARD_SECTION = Pattern.compile("class=\"un-dashboard-section\"");

    /**
     * Returns the page's declared title.
     *
     * @return the declared title
     */
    String getPageTitle();

    /**
     * Returns the text of every declared heading and paragraph block, in
     * declaration order.
     *
     * @return the declared block texts, empty when the page declares none
     */
    List<String> getPageTexts();

    /**
     * Returns how many entities the page embeds — zero for a static content
     * page, one per embedded entity for a dashboard.
     *
     * @return the embedded entity count
     */
    int getEmbeddedEntityCount();

    /**
     * Requests the page and asserts the declared title is the document title.
     */
    @Test
    @DisplayName("The htmx page renders its declared title as the document title")
    default void shouldRenderDeclaredTitleWhenPageRequested() {

        Assertions.assertEquals(getPageTitle(), documentTitle(renderedPage()), "the page's document title");
    }

    /**
     * Requests the page and asserts every declared heading and paragraph renders.
     */
    @Test
    @DisplayName("The htmx page renders every declared content block")
    default void shouldRenderDeclaredContentWhenPageRequested() {

        final String page = renderedPage();
        final List<String> missing = getPageTexts().stream().filter(text -> !page.contains(text)).toList();

        Assertions.assertTrue(missing.isEmpty(),
            () -> "the page should render every declared block; missing " + missing);
    }

    /**
     * Requests the page and asserts it renders one section per embedded entity.
     */
    @Test
    @DisplayName("The htmx page renders one section per embedded entity")
    default void shouldRenderOneSectionPerEmbeddedEntityWhenPageRequested() {

        final long sections = DASHBOARD_SECTION.matcher(renderedPage()).results().count();

        Assertions.assertEquals(getEmbeddedEntityCount(), sections, "the page's embedded entity sections");
    }

    private static @Nullable String documentTitle(final String page) {

        final Matcher title = DOCUMENT_TITLE.matcher(page);

        if (title.find()) {

            return title.group(1).strip();
        }
        return null;
    }

    private String renderedPage() {

        final @Nullable String body = requestClient().get()
            .uri(getBasePath())
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isEqualTo(PAGE_STATUS_OK)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        if (body == null) {

            throw new AssertionError("the page " + getBasePath() + " returned no body");
        }
        return HtmlUtils.htmlUnescape(body);
    }
}
