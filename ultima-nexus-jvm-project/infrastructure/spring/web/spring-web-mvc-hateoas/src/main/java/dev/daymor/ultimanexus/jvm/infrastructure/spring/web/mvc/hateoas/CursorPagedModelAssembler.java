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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * Builds {@link CursorPagedModel} instances from a
 * {@link CursoredPage}, encoding boundary cursors into the
 * inherited HAL {@code _links.next} / {@code _links.prev}
 * entries so HAL-aware clients navigate by URL without ever
 * touching the cursor encoder themselves.
 *
 * <p>
 * The assembler is intentionally a stateless static utility:
 * every navigation URL is built by direct
 * {@code String}-concatenation against the per-request URL
 * prefix the {@link HateoasLinkContextResolver} produces (the
 * "Tier-3" link-emission path the framework's HATEOAS surface
 * is designed around). No CGLIB proxy, no reflection — the cost
 * per link is one URL-encode call plus a handful of string
 * concatenations.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CursorPagedModel
 * @see    HateoasLinkContextResolver
 * @since  0.9.0
 */
public final class CursorPagedModelAssembler {

    /** {@code ?after=} query-parameter key used for forward navigation. */
    private static final String AFTER_PARAM = "after";

    /** {@code ?before=} query-parameter key used for backward navigation. */
    private static final String BEFORE_PARAM = "before";

    /** {@code &size=} query-parameter key carried into navigation links so the page size is preserved. */
    private static final String SIZE_PARAM = "size";

    /**
     * Generous slack the navigation-URL {@link StringBuilder} pre-allocates beyond
     * {@code urlPrefix + resourcePath} to absorb the cursor / size / base-query parameters
     * without re-growth on a typical page. Sized for a Base64-URL keyset cursor (~50 chars)
     * + the {@code "?after="} / {@code "&size="} keys + a short numeric size.
     */
    private static final int NAVIGATION_HREF_SLACK = 64;

    private CursorPagedModelAssembler() {

        // Not instantiable
    }

    /**
     * Assembles a {@code CursorPagedModel} for the given
     * cursor-mode page, encoding per-row cursors and adding
     * {@code _links.next} / {@code _links.prev} navigation links
     * when the page advertises them.
     *
     * @param  page                     The cursor-mode page produced by
     *                                  the persistence layer.
     * @param  encoder                  The encoder converting boundary
     *                                  cursors into opaque tokens.
     * @param  urlPrefix                The
     *                                  {@code scheme://host[:port]/contextPath}
     *                                  prefix the framework's
     *                                  {@link HateoasLinkContextResolver}
     *                                  produced for the current
     *                                  request — passed in by value
     *                                  so the assembler stays
     *                                  stateless.
     * @param  resourcePath             The collection resource path the
     *                                  navigation links target,
     *                                  e.g. {@code "/companies"}.
     *                                  Must start with {@code "/"}.
     * @param  baseQueryString          Additional query parameters to
     *                                  preserve across navigation
     *                                  (e.g.
     *                                  {@code "filter=nameContains:acme&sort=name,asc"}),
     *                                  or {@code null} / empty when
     *                                  none. Encoded by the caller.
     * @param  <T>                      The page content type.
     * @return                          A fully-populated model ready for
     *                                  serialization.
     * @throws NullPointerException     If {@code page},
     *                                  {@code encoder},
     *                                  {@code urlPrefix} or
     *                                  {@code resourcePath}
     *                                  is {@code null}.
     * @throws IllegalArgumentException If {@code resourcePath}
     *                                  does not start with
     *                                  {@code "/"}.
     */
    public static <T> CursorPagedModel<T> assemble(
        final CursoredPage<T> page, final CursorEncoder encoder, final String urlPrefix, final String resourcePath,
        @Nullable final String baseQueryString) {

        return assemble(page, encoder, urlPrefix, resourcePath, baseQueryString, Function.identity());
    }

    /**
     * Assembles a {@code CursorPagedModel} for the given
     * cursor-mode page, mapping each input row through
     * {@code rowMapper} to produce the model's content.
     *
     * <p>
     * This overload exists so the framework's HATEOAS controller
     * weave can wrap each row in
     * {@link org.springframework.hateoas.EntityModel} (with self
     * links + per-entity {@code LinkContribution} entries) without
     * the assembler having to know about Spring HATEOAS row
     * representations.
     * </p>
     *
     * @param  page                     The cursor-mode page produced
     *                                  by the persistence layer.
     * @param  encoder                  The encoder converting
     *                                  boundary cursors into opaque
     *                                  tokens.
     * @param  urlPrefix                The
     *                                  {@code scheme://host[:port]/contextPath}
     *                                  prefix the framework's
     *                                  {@link HateoasLinkContextResolver}
     *                                  produced for the current
     *                                  request.
     * @param  resourcePath             The collection resource path
     *                                  the navigation links target,
     *                                  e.g. {@code "/companies"}.
     *                                  Must start with {@code "/"}.
     * @param  baseQueryString          Additional query parameters
     *                                  to preserve across navigation,
     *                                  or {@code null} / empty when
     *                                  none.
     * @param  rowMapper                Converts each input row into
     *                                  the model's content type
     *                                  (typically wrapping in
     *                                  {@code EntityModel} with
     *                                  hypermedia links).
     * @param  <T>                      The input page content type.
     * @param  <U>                      The output model content type.
     * @return                          A fully-populated model ready
     *                                  for serialization.
     * @throws NullPointerException     If any argument is
     *                                  {@code null}.
     * @throws IllegalArgumentException If {@code resourcePath}
     *                                  does not start with
     *                                  {@code "/"}.
     */
    public static <T, U> CursorPagedModel<U> assemble(
        final CursoredPage<T> page, final CursorEncoder encoder, final String urlPrefix, final String resourcePath,
        @Nullable final String baseQueryString, final Function<? super T, ? extends U> rowMapper) {

        Objects.requireNonNull(page, "page");
        Objects.requireNonNull(encoder, "encoder");
        Objects.requireNonNull(urlPrefix, "urlPrefix");
        Objects.requireNonNull(resourcePath, "resourcePath");
        Objects.requireNonNull(rowMapper, "rowMapper");

        if (!resourcePath.startsWith("/")) {

            throw new IllegalArgumentException("resourcePath must start with '/', was '" + resourcePath + "'");
        }

        final List<String> rowTokens = encodeRowTokens(page, encoder);
        final Long totalElementsOrNull;

        if (page.hasTotals()) {

            totalElementsOrNull = page.totalElements();
        } else {

            totalElementsOrNull = null;
        }
        final CursorPagedModel.PageMetadata metadata = new CursorPagedModel.PageMetadata(page.pageRequest().size(),
            totalElementsOrNull, page.hasNext(), page.hasPrevious());
        final List<U> mappedContent = mapContent(page.content(), rowMapper);
        final CursorPagedModel<U> model = new CursorPagedModel<>(mappedContent, rowTokens, metadata);

        addNavigationLinks(page, encoder, urlPrefix, resourcePath, baseQueryString, model);
        return model;
    }

    private static <T, U> List<U> mapContent(final List<T> source, final Function<? super T, ? extends U> rowMapper) {

        if (source.isEmpty()) {

            return List.of();
        }
        final List<U> mapped = new ArrayList<>(source.size());

        for (final T row: source) {

            mapped.add(rowMapper.apply(row));
        }
        return mapped;
    }

    private static List<String> encodeRowTokens(final CursoredPage<?> page, final CursorEncoder encoder) {

        if (page.content().isEmpty()) {

            return List.of();
        }
        final List<String> tokens = new ArrayList<>(page.content().size());

        for (int i = 0; i < page.content().size(); i++) {

            tokens.add(encoder.encode(page.cursor(i)));
        }
        return tokens;
    }

    private static void addNavigationLinks(
        final CursoredPage<?> page, final CursorEncoder encoder, final String urlPrefix, final String resourcePath,
        @Nullable final String baseQueryString, final CursorPagedModel<?> model) {

        if (page.hasNext()) {

            final PageRequest.Cursor lastCursor = page.cursor(page.content().size() - 1);
            final String token = encoder.encode(lastCursor);
            final String href = buildNavigationHref(urlPrefix, resourcePath, AFTER_PARAM, token,
                page.pageRequest().size(), baseQueryString);
            model.add(Link.of(href, IanaLinkRelations.NEXT));
        }

        if (page.hasPrevious()) {

            final PageRequest.Cursor firstCursor = page.cursor(0);
            final String token = encoder.encode(firstCursor);
            final String href = buildNavigationHref(urlPrefix, resourcePath, BEFORE_PARAM, token,
                page.pageRequest().size(), baseQueryString);
            model.add(Link.of(href, IanaLinkRelations.PREV));
        }
    }

    private static String buildNavigationHref(
        final String urlPrefix, final String resourcePath, final String cursorParam, final String token, final int size,
        @Nullable final String baseQueryString) {

        final StringBuilder href
            = new StringBuilder(urlPrefix.length() + resourcePath.length() + NAVIGATION_HREF_SLACK).append(urlPrefix)
                .append(resourcePath)
                .append('?')
                .append(cursorParam)
                .append('=')
                .append(token)
                .append('&')
                .append(SIZE_PARAM)
                .append('=')
                .append(size);

        if (baseQueryString != null && !baseQueryString.isBlank()) {

            href.append('&').append(baseQueryString);
        }
        return href.toString();
    }
}
