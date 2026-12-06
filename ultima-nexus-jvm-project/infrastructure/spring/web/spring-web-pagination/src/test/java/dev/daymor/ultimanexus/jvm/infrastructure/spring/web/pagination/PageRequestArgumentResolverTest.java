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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PageRequestArgumentResolver} backed by a
 * {@link MockHttpServletRequest} so the resolver exercises real
 * query-string parsing instead of mocked stubs. Covers offset-mode
 * binding ({@code ?page=}, {@code ?size=}, {@code ?sort=},
 * {@code ?total=}) and cursor-mode binding ({@code ?cursor=true},
 * {@code ?after=}, {@code ?before=}).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PageRequestArgumentResolverTest {

    /** Default page size used in tests. */
    private static final int DEFAULT_SIZE = 20;

    /** Maximum page size used in tests. */
    private static final int MAX_SIZE = 100;

    /** Page-number parameter name. */
    private static final String PAGE_PARAM = "page";

    /** Page-size parameter name. */
    private static final String SIZE_PARAM = "size";

    /** Totals-toggle parameter name. */
    private static final String TOTAL_PARAM = "total";

    /** Cursor-next parameter name. */
    private static final String AFTER_PARAM = "after";

    /** Cursor-previous parameter name. */
    private static final String BEFORE_PARAM = "before";

    /** Sort directive parameter name. */
    private static final String SORT_PARAM = "sort";

    /** Property name used by the sample cursor tokens. */
    private static final String NAME_PROPERTY = "name";

    /** Sample key value used by cursor-next tests. */
    private static final String ALICE_VALUE = "Alice";

    /** Sample key value used by cursor-previous tests. */
    private static final String BOB_VALUE = "Bob";

    /** Page number used by paging tests. */
    private static final long PAGE_THREE = 3L;

    /** Reduced page-size value used to verify size clamping does not apply. */
    private static final int REDUCED_SIZE = 5;

    /** Resolver under test. */
    private PageRequestArgumentResolver resolver;

    /** Real encoder used to build sample tokens shared across tests. */
    private Base64CursorEncoder encoder;

    /** The mocked servlet request used to feed query parameters. */
    private MockHttpServletRequest servletRequest;

    @BeforeEach
    void setUp() {

        encoder = new Base64CursorEncoder();
        resolver = new PageRequestArgumentResolver(new PaginationProperties(DEFAULT_SIZE, MAX_SIZE, true), encoder);
        servletRequest = new MockHttpServletRequest();
    }

    private FindAllQuery<?> resolve() {

        return (FindAllQuery<?>) resolver.resolveArgument(null, null, new ServletWebRequest(servletRequest), null);
    }

    private String tokenFor(final String key, final String value) {

        return encoder.encode(PageRequest.Cursor.forKeyset(Map.of(key, value)));
    }

    @Nested
    class OffsetMode {

        @Test
        void shouldDefaultToFirstPageWhenNoParameters() {

            final FindAllQuery<?> result = resolve();

            assertThat(result.request()).isInstanceOf(OffsetPageRequest.class);
            assertThat(result.request().page()).isEqualTo(PageRequest.FIRST_PAGE);
            assertThat(result.request().size()).isEqualTo(DEFAULT_SIZE);
            assertThat(result.order().isUnsorted()).isTrue();
        }

        @Test
        void shouldClampSizeAboveMaximum() {

            servletRequest.addParameter(SIZE_PARAM, "999");

            final FindAllQuery<?> result = resolve();

            assertThat(result.request().size()).isEqualTo(MAX_SIZE);
        }

        @Test
        void shouldHonourPageNumber() {

            servletRequest.addParameter(PAGE_PARAM, Long.toString(PAGE_THREE));

            final FindAllQuery<?> result = resolve();

            assertThat(result.request().page()).isEqualTo(PAGE_THREE);
        }

        @Test
        void shouldRefusePageBeforeTheFirstAsInvalidInput() {

            // A zero-based caller asking for page 0 would otherwise be answered with page 1, and then
            // again with page 1 for its "second" page -- reading the same rows twice without noticing.
            servletRequest.addParameter(PAGE_PARAM, "0");

            assertThatThrownBy(PageRequestArgumentResolverTest.this::resolve).isInstanceOf(InvalidInputException.class)
                .hasMessage("Invalid input: page: pages are numbered from 1, was 0");
        }
    }

    @Nested
    class CursorMode {

        @Test
        void shouldBindCursorNextWhenAfterPresent() {

            servletRequest.addParameter(AFTER_PARAM, tokenFor(NAME_PROPERTY, ALICE_VALUE));

            final FindAllQuery<?> result = resolve();

            assertThat(result.request()).isInstanceOf(CursorPageRequest.class);
            assertThat(result.request().mode()).isEqualTo(PageRequest.Mode.CURSOR_NEXT);
            assertThat(result.request().cursor()).isPresent();
            assertThat(result.request().cursor().orElseThrow().keyset()).containsEntry(NAME_PROPERTY, ALICE_VALUE);
        }

        @Test
        void shouldBindCursorPreviousWhenBeforePresent() {

            servletRequest.addParameter(BEFORE_PARAM, tokenFor(NAME_PROPERTY, BOB_VALUE));

            final FindAllQuery<?> result = resolve();

            assertThat(result.request()).isInstanceOf(CursorPageRequest.class);
            assertThat(result.request().mode()).isEqualTo(PageRequest.Mode.CURSOR_PREVIOUS);
            assertThat(result.request().cursor().orElseThrow().keyset()).containsEntry(NAME_PROPERTY, BOB_VALUE);
        }

        @Test
        void shouldPreferAfterWhenBothPresent() {

            servletRequest.addParameter(AFTER_PARAM, tokenFor(NAME_PROPERTY, ALICE_VALUE));
            servletRequest.addParameter(BEFORE_PARAM, tokenFor(NAME_PROPERTY, BOB_VALUE));

            final FindAllQuery<?> result = resolve();

            assertThat(result.request().mode()).isEqualTo(PageRequest.Mode.CURSOR_NEXT);
        }

        @Test
        void shouldFallBackToOffsetWhenAfterIsBlank() {

            servletRequest.addParameter(AFTER_PARAM, "");

            final FindAllQuery<?> result = resolve();

            assertThat(result.request()).isInstanceOf(OffsetPageRequest.class);
        }

        @Test
        void shouldHonourSizeAndTotalAlongsideAfter() {

            servletRequest.addParameter(AFTER_PARAM, tokenFor(NAME_PROPERTY, ALICE_VALUE));
            servletRequest.addParameter(SIZE_PARAM, Integer.toString(REDUCED_SIZE));
            servletRequest.addParameter(TOTAL_PARAM, "false");

            final FindAllQuery<?> result = resolve();

            assertThat(result.request().size()).isEqualTo(REDUCED_SIZE);
            assertThat(result.request().requestTotal()).isFalse();
        }
    }

    @Nested
    class SortBinding {

        @Test
        void shouldBindMultipleSortDirectives() {

            servletRequest.addParameter(SORT_PARAM, "name,asc");
            servletRequest.addParameter(SORT_PARAM, "createdAt,desc");

            final FindAllQuery<?> result = resolve();

            assertThat(result.order().isUnsorted()).isFalse();
            assertThat(result.order().sorts()).hasSize(2);
        }
    }

    @Nested
    class ExpandBinding {

        /** Eager-fetch parameter name. */
        private static final String EXPAND_PARAM = "expand";

        /** First sample relationship path. */
        private static final String COMPANY = "company";

        /** Second sample relationship path. */
        private static final String TAGS = "tags";

        /** Nested sample relationship path. */
        private static final String COMPANY_ADDRESS = "company.address";

        @Test
        void shouldDefaultToEmptyFetchPlanWhenExpandAbsent() {

            final FindAllQuery<?> result = resolve();

            assertThat(result.fetchPlan().isEmpty()).isTrue();
        }

        @Test
        void shouldBindRepeatedExpandValues() {

            servletRequest.addParameter(EXPAND_PARAM, COMPANY);
            servletRequest.addParameter(EXPAND_PARAM, TAGS);

            final FindAllQuery<?> result = resolve();

            assertThat(result.fetchPlan().paths()).containsExactly(COMPANY, TAGS);
        }

        @Test
        void shouldBindCommaSeparatedExpandValue() {

            servletRequest.addParameter(EXPAND_PARAM, COMPANY + ',' + TAGS);

            final FindAllQuery<?> result = resolve();

            assertThat(result.fetchPlan().paths()).containsExactly(COMPANY, TAGS);
        }

        @Test
        void shouldBindNestedDottedExpandPath() {

            servletRequest.addParameter(EXPAND_PARAM, COMPANY_ADDRESS);

            final FindAllQuery<?> result = resolve();

            assertThat(result.fetchPlan().paths()).containsExactly(COMPANY_ADDRESS);
        }

        @Test
        void shouldDeduplicateExpandValuesAcrossRepeatedAndCommaForms() {

            servletRequest.addParameter(EXPAND_PARAM, COMPANY + ',' + TAGS);
            servletRequest.addParameter(EXPAND_PARAM, TAGS);

            final FindAllQuery<?> result = resolve();

            assertThat(result.fetchPlan().paths()).containsExactly(COMPANY, TAGS);
        }

        @Test
        void shouldIgnoreBlankAndEmptyExpandTokens() {

            servletRequest.addParameter(EXPAND_PARAM, "  ");
            servletRequest.addParameter(EXPAND_PARAM, "");
            servletRequest.addParameter(EXPAND_PARAM, COMPANY + ", ");

            final FindAllQuery<?> result = resolve();

            assertThat(result.fetchPlan().paths()).containsExactly(COMPANY);
        }
    }
}
