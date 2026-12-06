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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.StringJoiner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * The requests and reads the htmx frontend suites share: creating a row through the form, fetching a
 * server-rendered page, and reading the new row's identifier back from the list.
 *
 * @author Malcolm Rozé
 * @see    FTFrontendFullstackTest
 * @since  0.9.0
 */
final class FrontendPages {

    /** HTTP 200 OK. */
    static final int HTTP_OK = 200;

    /** The path segment an edit form is served under, followed by the record's id. */
    static final String FORM_PATH = "/form/";

    /** Assertion message when the list HTML exposes no edit link to read the row identifier from. */
    static final String NO_EDIT_LINK = "htmx list must expose an edit link carrying the row identifier";

    /**
     * Extracts the entity identifier from an edit link {@code .../form/{id}} in the list HTML.
     *
     * <p>
     * The row the test just created is the <em>last</em> match, not the first: the list renders in ascending
     * identifier order, and the framework's identifiers are time-ordered, so the newest row sorts last.
     * </p>
     */
    private static final Pattern EDIT_LINK_ID = Pattern.compile("/form/([^\"'/]+)");

    private FrontendPages() {

        // Not instantiable
    }

    /**
     * Submits the create form and returns the identifier of the row it stored.
     *
     * @param  test the suite issuing the requests
     * @param  form the form description
     * @return      the new row's identifier
     */
    static String createRowAndReadId(final FTTestBase test, final FrontendCreateForm form) {

        postForm(test, form.uiBasePath(), form);
        return extractCreatedId(fetchHtml(test, form.uiBasePath()));
    }

    /**
     * Submits the form values to a path and asserts the redirect that follows a stored form.
     *
     * @param test the suite issuing the request
     * @param uri  the path to post to
     * @param form the form description
     */
    static void postForm(final FTTestBase test, final String uri, final FrontendCreateForm form) {

        test.requestClient()
            .post()
            .uri(uri)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(encodeForm(form.fieldValues()))
            .exchange()
            .expectStatus()
            .is3xxRedirection();
    }

    /**
     * Fetches a server-rendered page as HTML.
     *
     * @param  test the suite issuing the request
     * @param  uri  the page path
     * @return      the page body
     */
    static @Nullable String fetchHtml(final FTTestBase test, final String uri) {

        return test.requestClient()
            .get()
            .uri(uri)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    /**
     * Asserts the page carries the framework marker and every submitted value.
     *
     * @param body        the rendered page
     * @param marker      the framework's CSS marker for the view
     * @param fieldValues the submitted values the page must show
     */
    static void assertContainsValues(
        final @Nullable String body, final String marker, final Map<String, String> fieldValues) {

        if (body == null || !body.contains(marker)) {

            throw new AssertionError("rendered htmx view must carry the framework marker " + marker);
        }

        for (final String value: fieldValues.values()) {

            if (!body.contains(value)) {

                throw new AssertionError("rendered htmx view must carry the value \"" + value + "\"");
            }
        }
    }

    private static String extractCreatedId(final @Nullable String listBody) {

        if (listBody == null) {

            throw new AssertionError(NO_EDIT_LINK);
        }
        final Matcher matcher = EDIT_LINK_ID.matcher(listBody);
        String created = null;

        while (matcher.find()) {

            created = matcher.group(1);
        }

        if (created == null) {

            throw new AssertionError(NO_EDIT_LINK);
        }
        return created;
    }

    private static String encodeForm(final Map<String, String> fieldValues) {

        final StringJoiner joiner = new StringJoiner("&");

        for (final Map.Entry<String, String> entry: fieldValues.entrySet()) {

            joiner.add(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                + "="
                + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        return joiner.toString();
    }
}
