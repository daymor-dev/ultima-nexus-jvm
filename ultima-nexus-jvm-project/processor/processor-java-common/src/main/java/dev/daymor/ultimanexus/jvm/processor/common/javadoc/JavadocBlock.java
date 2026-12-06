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

package dev.daymor.ultimanexus.jvm.processor.common.javadoc;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Structured view of a parsed Javadoc comment block.
 *
 * <p>
 * Carries the pieces consumers (OpenAPI spec generation, test
 * generation, logging) need from the user's Javadoc on an
 * annotated element: the summary sentence, the body, the
 * standard tags, and the non-standard {@code &#64;example} tag
 * the framework introduces for OpenAPI example payloads.
 * Insertion order is preserved for {@code @param} and
 * {@code @throws} so generators emit them in source order.
 * </p>
 *
 * {@snippet :
 *
 * JavadocBlock block = JavadocExtractor.parse(rawComment);
 *
 * String summary = block.summary();
 *
 * String description = block.description();
 *
 * String idDoc = block.params().get("id");
 *
 * String returnsDoc = block.returns();
 *
 * String example = block.example();
 * }
 *
 * @param  summary     first sentence of the comment; empty string
 *                     when the block is absent or contains only tags
 * @param  description text after the summary and before the first
 *                     tag; empty string when only a summary is
 *                     present
 * @param  params      ordered map of {@code &#64;param} tags keyed
 *                     by parameter name
 * @param  returns     {@code &#64;return} tag text, or {@code null}
 *                     when absent
 * @param  example     {@code &#64;example} tag text used as the
 *                     {@code @Schema(example = ...)} payload for
 *                     OpenAPI generation, or {@code null} when
 *                     absent
 * @param  metaTags    bundle of the rarely-consulted tags
 *                     ({@code &#64;since}, {@code &#64;deprecated},
 *                     {@code &#64;throws})
 * @author             Malcolm Rozé
 * @see                JavadocExtractor
 * @since              0.9.0
 */
public record JavadocBlock(
    String summary, String description, Map<String, String> params, @Nullable String returns, @Nullable String example,
    MetaTags metaTags) {

    /** Sentinel block returned when the source element has no Javadoc. */
    public static final JavadocBlock EMPTY
        = new JavadocBlock("", "", Map.of(), null, null, new MetaTags(null, null, Map.of()));

    /**
     * Validates required components and wraps the params map in
     * an insertion-order-preserving unmodifiable view.
     */
    public JavadocBlock {

        Objects.requireNonNull(summary, "summary");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(params, "params");
        Objects.requireNonNull(metaTags, "metaTags");
        params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }

    /**
     * Returns {@code true} when no information was extracted.
     *
     * <p>
     * Useful as a one-line guard in generators: callers can skip
     * emission of optional {@code @Operation(description = ...)}
     * or {@code @Schema(description = ...)} attributes when the
     * source carried no documentation.
     * </p>
     *
     * {@snippet :
     *
     * if (!block.isEmpty()) {
     *
     *     methodBuilder.addAnnotation(operationAnnotation(block));
     * }
     * }
     *
     * @return {@code true} when summary, description, all tags,
     *         and the {@code &#64;example} payload are empty
     */
    public boolean isEmpty() {

        return summary.isEmpty()
            && description.isEmpty()
            && params.isEmpty()
            && returns == null
            && example == null
            && metaTags.isEmpty();
    }

    /**
     * Returns {@link #summary()} with inline tags resolved, HTML
     * tags stripped, and entities decoded.
     *
     * @return the plain-text summary, suitable for embedding in
     *         generated artefacts
     */
    public String plainSummary() {

        return JavadocText.toPlainText(summary);
    }

    /**
     * Returns {@link #description()} with inline tags resolved,
     * HTML tags stripped, and entities decoded.
     *
     * @return the plain-text description, suitable for embedding
     *         in generated artefacts
     */
    public String plainDescription() {

        return JavadocText.toPlainText(description);
    }

    /**
     * Convenience accessor for the {@code &#64;since} tag bundled
     * under {@link #metaTags()}.
     *
     * @return the {@code &#64;since} tag text, or {@code null}
     *         when absent
     */
    @Nullable
    public String since() {

        return metaTags.since();
    }

    /**
     * Convenience accessor for the {@code &#64;deprecated} tag
     * bundled under {@link #metaTags()}.
     *
     * @return the {@code &#64;deprecated} tag text, or {@code null}
     *         when absent
     */
    @Nullable
    public String deprecated() {

        return metaTags.deprecated();
    }

    /**
     * Convenience accessor for the {@code &#64;throws} tags
     * bundled under {@link #metaTags()}.
     *
     * @return the ordered map of {@code &#64;throws} tags keyed by
     *         exception name
     */
    public Map<String, String> throwsTags() {

        return metaTags.throwsTags();
    }

    /**
     * Bundle of the rarely-consulted Javadoc tags. Kept in a
     * sub-record so {@link JavadocBlock} stays within the
     * framework's record-component readability ceiling while
     * leaving room for the OpenAPI-driven {@code &#64;example}
     * tag at the top level.
     *
     * @param  since      the {@code &#64;since} tag text, or
     *                    {@code null} when absent
     * @param  deprecated the {@code &#64;deprecated} tag text, or
     *                    {@code null} when absent
     * @param  throwsTags ordered map of {@code &#64;throws} tags
     *                    keyed by exception name
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record MetaTags(@Nullable String since, @Nullable String deprecated, Map<String, String> throwsTags) {

        /**
         * Validates the required {@code throwsTags} component and
         * wraps it in an insertion-order-preserving unmodifiable
         * view.
         */
        public MetaTags {

            Objects.requireNonNull(throwsTags, "throwsTags");
            throwsTags = Collections.unmodifiableMap(new LinkedHashMap<>(throwsTags));
        }

        /**
         * Returns {@code true} when no meta tag was extracted.
         *
         * @return {@code true} when all three tag slots are empty
         */
        public boolean isEmpty() {

            return since == null && deprecated == null && throwsTags.isEmpty();
        }
    }
}
