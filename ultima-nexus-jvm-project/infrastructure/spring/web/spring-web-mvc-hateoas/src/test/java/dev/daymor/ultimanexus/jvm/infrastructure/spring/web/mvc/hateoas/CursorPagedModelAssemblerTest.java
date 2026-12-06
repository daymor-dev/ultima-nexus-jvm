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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.hateoas.IanaLinkRelations;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CursorPagedModelAssemblerTest {

    /** Sample row used to populate page content. */
    private static final String ROW_A = "row-a";

    /** Second sample row for pages with hasNext / hasPrevious behaviour. */
    private static final String ROW_B = "row-b";

    /** URL prefix produced by HateoasLinkContextResolver in the test. */
    private static final String URL_PREFIX = "http://api.example.test";

    /** Resource path the navigation links target. */
    private static final String COLLECTION_PATH = "/companies";

    /** Default page size used across the assembler tests. */
    private static final int DEFAULT_SIZE = 2;

    /** Trailing query-string fragment shared by the next/prev assertions for a 2-element page. */
    private static final String SIZE_SUFFIX = "}&size=" + DEFAULT_SIZE;

    /** Stub-encoder token prefix the assertions concatenate the row identifier into. */
    private static final String TOKEN_PREFIX = "tk-{id=";

    /** Sample total-element count used by the totals propagation case. */
    private static final long SAMPLE_TOTAL = 42L;

    /**
     * Stub encoder that emits {@code "tk-" + keyset.toString()} so
     * tests assert on a deterministic, recognisable token without
     * pulling in the production Base64 encoder.
     */
    private static final CursorEncoder STUB_ENCODER = new CursorEncoder() {

        @Override
        public String encode(final PageRequest.Cursor cursor) {

            return "tk-" + cursor.keyset();
        }

        @Override
        public PageRequest.Cursor decode(final String token) {

            throw new UnsupportedOperationException("decode is not exercised by the assembler tests");
        }
    };

    @Test
    void shouldAssembleEmptyModelWithNoNavigationLinksWhenPageHasNoRows() {

        final CursoredPage<String> page
            = CursorPage.empty((CursorPageRequest) PageRequest.initialCursor(DEFAULT_SIZE, false));

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, null);

        assertThat(model.getContent()).isEmpty();
        assertThat(model.getCursorTokens()).isEmpty();
        assertThat(model.hasNext()).isFalse();
        assertThat(model.hasPrevious()).isFalse();
        assertThat(model.getLinks()).isEmpty();
    }

    @Test
    void shouldAddNextLinkWithEncodedTokenAndSizeParamWhenPageHasNext() {

        final CursoredPage<String> page = fullPageOf(ROW_A, ROW_B);

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, null);

        assertThat(model.hasNext()).isTrue();
        assertThat(model.getLink(IanaLinkRelations.NEXT)).isPresent()
            .get()
            .extracting(link -> link.getHref())
            .isEqualTo(URL_PREFIX + COLLECTION_PATH + "?after=" + TOKEN_PREFIX + ROW_B + SIZE_SUFFIX);
    }

    @Test
    void shouldAddPrevLinkWithEncodedFirstRowTokenWhenPageHasPrevious() {

        final CursoredPage<String> page = fullPageOf(ROW_A, ROW_B);

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, null);

        assertThat(model.hasPrevious()).isTrue();
        assertThat(model.getLink(IanaLinkRelations.PREV)).isPresent()
            .get()
            .extracting(link -> link.getHref())
            .isEqualTo(URL_PREFIX + COLLECTION_PATH + "?before=" + TOKEN_PREFIX + ROW_A + SIZE_SUFFIX);
    }

    @Test
    void shouldEncodeOneCursorPerRowAndExposeThemViaTokensByIndex() {

        final CursoredPage<String> page = fullPageOf(ROW_A, ROW_B);

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, null);

        assertThat(model.getCursorTokens()).containsExactly(TOKEN_PREFIX + ROW_A + "}", TOKEN_PREFIX + ROW_B + "}");
    }

    @Test
    void shouldAppendBaseQueryStringWhenProvidedSoFilterAndSortAreCarriedAcrossNavigation() {

        final CursoredPage<String> page = fullPageOf(ROW_A, ROW_B);
        final String baseQuery = "filter=nameContains:acme&sort=name,asc";

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, baseQuery);

        assertThat(model.getLink(IanaLinkRelations.NEXT)).isPresent()
            .get()
            .extracting(link -> link.getHref())
            .asString()
            .endsWith("&" + baseQuery);
    }

    @Test
    void shouldRejectResourcePathThatDoesNotStartWithSlash() {

        final CursoredPage<String> page = fullPageOf(ROW_A, ROW_B);

        assertThatThrownBy(() -> CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, "companies", null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("resourcePath must start with '/'");
    }

    @Test
    void shouldPropagateTotalElementsToPageMetadataWhenPageHasTotals() {

        final CursorPageRequest request = (CursorPageRequest) PageRequest.initialCursor(DEFAULT_SIZE, true);
        final CursorPage<String> page
            = CursorPage.of(List.of(ROW_A, ROW_B), List.of(PageRequest.Cursor.forKeyset(Map.of("id", ROW_A)),
                PageRequest.Cursor.forKeyset(Map.of("id", ROW_B))), request, SAMPLE_TOTAL);

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, null);

        assertThat(model.getPage().totalElementsOrNull()).isEqualTo(SAMPLE_TOTAL);
    }

    @Test
    void shouldEmitOnlyPrevLinkAndOmitNextLinkWhenPartialPageHasFewerRowsThanPageSize() {

        final CursorPageRequest request = (CursorPageRequest) PageRequest.initialCursor(DEFAULT_SIZE, false);
        final CursorPage<String> partialPage
            = CursorPage.of(List.of(ROW_A), List.of(PageRequest.Cursor.forKeyset(Map.of("id", ROW_A))), request);

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(partialPage, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, null);

        assertThat(model.hasNext()).isFalse();
        assertThat(model.hasPrevious()).isTrue();
        assertThat(model.getLink(IanaLinkRelations.NEXT)).isEmpty();
        assertThat(model.getLink(IanaLinkRelations.PREV)).isPresent();
    }

    @Test
    void shouldNotAppendAmpersandWhenBaseQueryStringIsEmpty() {

        final CursoredPage<String> page = fullPageOf(ROW_A, ROW_B);

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, "");

        assertThat(model.getLink(IanaLinkRelations.NEXT)).isPresent()
            .get()
            .extracting(link -> link.getHref())
            .asString()
            .endsWith(SIZE_SUFFIX);
    }

    @Test
    void shouldNotAppendAmpersandWhenBaseQueryStringIsBlank() {

        final CursoredPage<String> page = fullPageOf(ROW_A, ROW_B);

        final CursorPagedModel<String> model
            = CursorPagedModelAssembler.assemble(page, STUB_ENCODER, URL_PREFIX, COLLECTION_PATH, "   ");

        assertThat(model.getLink(IanaLinkRelations.PREV)).isPresent()
            .get()
            .extracting(link -> link.getHref())
            .asString()
            .endsWith(SIZE_SUFFIX);
    }

    /**
     * Builds a "full" cursor page (size == content.size()) so
     * {@code hasNext()} returns true; first-page so
     * {@code hasPrevious()} also returns true. Both rows carry a
     * keyset-cursor whose only entry's value is the row string,
     * giving the stub encoder a deterministic token to emit.
     *
     * @param  first  Identifier for the first row; flows into its
     *                keyset cursor.
     * @param  second Identifier for the second row; flows into its
     *                keyset cursor.
     * @return        A 2-row cursor page with hasNext + hasPrevious
     *                both true.
     */
    private static CursorPage<String> fullPageOf(final String first, final String second) {

        final CursorPageRequest request = (CursorPageRequest) PageRequest.initialCursor(DEFAULT_SIZE, false);
        return CursorPage.of(List.of(first, second), List.of(PageRequest.Cursor.forKeyset(Map.of("id", first)),
            PageRequest.Cursor.forKeyset(Map.of("id", second))), request);
    }
}
