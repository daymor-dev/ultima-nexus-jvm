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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.RepresentationModel;

/**
 * Hypermedia response carrier for cursor-paginated results.
 *
 * <p>
 * Spring HATEOAS's built-in {@code PagedModel} expresses an
 * offset-paginated page: its {@code PageMetadata}
 * {@code (size, totalElements, totalPages, number)} shape has no
 * room for keyset cursors. {@code CursorPagedModel} is the
 * cursor-mode equivalent: it carries the page rows, an encoded
 * opaque token per row, the page size, and (when the underlying
 * query was asked to compute it) the total element count. The
 * navigation tokens for the boundary rows are surfaced as
 * inherited HAL {@code _links.next} / {@code _links.prev}
 * entries, so HAL-aware clients follow them by URL without ever
 * needing to re-encode anything client-side.
 * </p>
 *
 * <p>
 * The model is immutable from the perspective of cursor data
 * (per-row tokens, page size, total) — those are captured at
 * construction. The inherited {@code RepresentationModel} link
 * collection remains mutable so framework code (or a
 * {@code LinkContribution}) can add further links after
 * construction.
 * </p>
 *
 * <p>
 * Build instances via {@link CursorPagedModelAssembler} — that
 * is the only sanctioned construction path; the assembler does
 * the cursor-encoding work and adds the next/prev links so the
 * model stays a pure data carrier.
 * </p>
 *
 * @param  <T> The type of the page content.
 * @author     Malcolm Rozé
 * @see        CursorPagedModelAssembler
 * @since      0.9.0
 */
public final class CursorPagedModel<T> extends RepresentationModel<CursorPagedModel<T>> {

    /** Defensively-copied immutable view of the page content. */
    private final List<T> content;

    /**
     * Per-row encoded cursor tokens, parallel to {@link #content}
     * (same size, same order). Defensively-copied immutable view.
     */
    private final List<String> cursorTokens;

    /** Cursor-mode page metadata co-located in a single nested record for compact serialization. */
    private final PageMetadata page;

    /**
     * Builds a {@code CursorPagedModel} from already-encoded
     * cursor tokens and page metadata. Public so the
     * {@link CursorPagedModelAssembler} can call it; user code
     * should go through the assembler instead because it also
     * threads the next/prev navigation links into the inherited
     * {@code RepresentationModel} link collection.
     *
     * @param content      The page rows.
     * @param cursorTokens Encoded opaque token per row (parallel
     *                     to {@code content}).
     * @param page         Cursor-mode page metadata (size, total,
     *                     hasNext / hasPrevious flags).
     */
    @SuppressWarnings("PMD.CallSuperInConstructor")
    public CursorPagedModel(final List<T> content, final List<String> cursorTokens, final PageMetadata page) {

        // Implicit no-arg super() — Checkstyle's AvoidNoArgumentSuperConstructorCall forbids the explicit form.
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(cursorTokens, "cursorTokens");
        Objects.requireNonNull(page, "page");

        if (content.size() != cursorTokens.size()) {

            throw new IllegalArgumentException(
                "content size (" + content.size() + ") must match cursorTokens size (" + cursorTokens.size() + ")");
        }
        this.content = List.copyOf(content);
        this.cursorTokens = List.copyOf(cursorTokens);
        this.page = page;
    }

    /**
     * Returns the page rows in their natural query order.
     *
     * @return An unmodifiable view of the content list; never
     *         {@code null}, possibly empty.
     */
    public List<T> getContent() {

        return content;
    }

    /**
     * Returns the encoded opaque cursor tokens — one per row in
     * {@link #getContent()}, same order — clients can replay
     * later as the {@code ?after=} or {@code ?before=} parameter
     * of a follow-up request to anchor pagination at that
     * specific row.
     *
     * @return An unmodifiable view of the cursor tokens; never
     *         {@code null}, possibly empty.
     */
    public List<String> getCursorTokens() {

        return cursorTokens;
    }

    /**
     * Returns the cursor-mode page metadata.
     *
     * @return The page metadata; never {@code null}.
     */
    public PageMetadata getPage() {

        return page;
    }

    /**
     * Returns whether this page advertises a next page via the
     * inherited {@code _links.next} entry.
     *
     * @return {@code true} when a next page is reachable.
     */
    public boolean hasNext() {

        return page.hasNext();
    }

    /**
     * Returns whether this page advertises a previous page via
     * the inherited {@code _links.prev} entry.
     *
     * @return {@code true} when a previous page is reachable.
     */
    public boolean hasPrevious() {

        return page.hasPrevious();
    }

    /**
     * Returns the per-row cursor tokens keyed by their row's
     * 0-indexed position in {@link #getContent()} — useful when
     * a client wants to anchor a future request at a specific
     * row without having to count list indices.
     *
     * @return An unmodifiable insertion-ordered map; empty when
     *         the page carries no rows.
     */
    public Map<Integer, String> tokensByIndex() {

        if (cursorTokens.isEmpty()) {

            return Collections.emptyMap();
        }
        final Map<Integer, String> indexed = new LinkedHashMap<>(cursorTokens.size());

        for (int i = 0; i < cursorTokens.size(); i++) {

            indexed.put(i, cursorTokens.get(i));
        }
        return Collections.unmodifiableMap(indexed);
    }

    @Override
    public boolean equals(@Nullable final Object other) {

        if (this == other) {

            return true;
        }

        if (!(other instanceof final CursorPagedModel<?> that)) {

            return false;
        }

        if (!super.equals(other)) {

            return false;
        }
        return Objects.equals(content, that.content)
            && Objects.equals(cursorTokens, that.cursorTokens)
            && Objects.equals(page, that.page);
    }

    @Override
    public int hashCode() {

        return Objects.hash(super.hashCode(), content, cursorTokens, page);
    }

    /**
     * Cursor-mode page metadata co-located on the response.
     *
     * <p>
     * Mirrors the shape of Spring HATEOAS's {@code PageMetadata}
     * for offset pagination but drops the misleading
     * {@code number} field (cursor pages have no stable numeric
     * index) and folds in the {@code hasNext} / {@code hasPrevious}
     * boundary flags HAL clients otherwise have to infer from the
     * presence of {@code _links.next} / {@code _links.prev}.
     * </p>
     *
     * @param size                The page size the request asked
     *                            for.
     * @param totalElementsOrNull The total element count when
     *                            requested via
     *                            {@code requestTotal = true};
     *                            {@code null} otherwise.
     * @param hasNext             Whether a next page exists
     *                            ({@code true} ⇒ a
     *                            {@code _links.next} entry is
     *                            present in the response).
     * @param hasPrevious         Whether a previous page exists
     *                            ({@code true} ⇒ a
     *                            {@code _links.prev} entry is
     *                            present in the response).
     */
    public record PageMetadata(int size, @Nullable Long totalElementsOrNull, boolean hasNext, boolean hasPrevious) {

        /**
         * Canonical constructor — rejects negative {@code size}
         * or {@code totalElementsOrNull} so a malformed page
         * never reaches a client.
         *
         * @param size                Page size; must be &gt; 0.
         * @param totalElementsOrNull Total elements; must be
         *                            {@code null} or
         *                            &ge; 0.
         * @param hasNext             Next-page presence flag.
         * @param hasPrevious         Previous-page presence
         *                            flag.
         */
        public PageMetadata {

            if (size <= 0) {

                throw new IllegalArgumentException("size must be > 0, was " + size);
            }

            if (totalElementsOrNull != null && totalElementsOrNull < 0L) {

                throw new IllegalArgumentException("totalElements must be >= 0, was " + totalElementsOrNull);
            }
        }
    }
}
