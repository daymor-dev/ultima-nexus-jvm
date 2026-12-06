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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Extracts structured Javadoc from annotated source elements at
 * compile time.
 *
 * <p>
 * Wraps {@link javax.lang.model.util.Elements#getDocComment(javax.lang.model.element.Element)} and parses the
 * raw comment text into a {@link JavadocBlock}. The parser
 * recognises the five standard tags Ultima Nexus generators
 * care about ({@code @param}, {@code @return}, {@code @since},
 * {@code @deprecated}, {@code @throws}); other tags are silently
 * dropped to keep generated artefacts tidy.
 * </p>
 *
 * {@snippet :
 *
 * Elements elements = processingEnv.getElementUtils();
 * TypeElement record = elements.getTypeElement("com.example.Company");
 *
 * JavadocBlock block = JavadocExtractor.parse(rawComment);
 *
 * if (!block.isEmpty()) {
 *
 *     openApiMethod.addAnnotation(operationFor(block));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JavadocBlock
 * @since  0.9.0
 */
public final class JavadocExtractor {

    /** The {@code &#64;param} tag token. */
    private static final String TAG_PARAM = "@param";

    /** The {@code &#64;return} tag token. */
    private static final String TAG_RETURN = "@return";

    /** The {@code &#64;since} tag token. */
    private static final String TAG_SINCE = "@since";

    /** The {@code &#64;deprecated} tag token. */
    private static final String TAG_DEPRECATED = "@deprecated";

    /** The {@code &#64;throws} tag token. */
    private static final String TAG_THROWS = "@throws";

    /** Alias for {@code &#64;throws} per the Javadoc tool. */
    private static final String TAG_EXCEPTION = "@exception";

    /**
     * Framework-introduced tag whose body is emitted verbatim as
     * the {@code @Schema(example = ...)} payload on OpenAPI
     * schemas. Not a standard Javadoc tag; tooling that does not
     * recognise it simply renders the body as descriptive text.
     */
    private static final String TAG_EXAMPLE = "@example";

    /** Period character used to detect sentence boundaries. */
    private static final char PERIOD = '.';

    /**
     * Tokens that, when ending in {@code .}, are abbreviations
     * rather than sentence terminators. Stored lower-cased; lookup
     * normalises the candidate.
     */
    private static final Set<String> KNOWN_ABBREVIATIONS = Set.of("e.g.", "i.e.", "etc.", "cf.", "vs.", "viz.", "al.",
        "mr.", "mrs.", "ms.", "dr.", "sr.", "jr.", "prof.", "u.s.", "u.k.", "u.s.a.", "a.m.", "p.m.", "no.", "vol.");

    private JavadocExtractor() {

        // Not instantiable
    }

    /**
     * Parses a raw Javadoc body into structured form.
     *
     * <p>
     * The input is the asterisk-stripped body returned by
     * the host compiler's doc-comment lookup (leading {@code *}
     * margin already removed, lines separated by {@code \n}).
     * </p>
     *
     * @param  raw the raw comment, or {@code null}
     * @return     the parsed block, never {@code null}
     */
    public static JavadocBlock parse(@Nullable final String raw) {

        if (raw == null || raw.isBlank()) {

            return JavadocBlock.EMPTY;
        }
        final List<String> bodyLines = new ArrayList<>();
        final List<RawTag> rawTags = new ArrayList<>();
        partition(raw, bodyLines, rawTags);
        final ParsedTags parsedTags = fold(rawTags);
        final String body = joinBody(bodyLines);
        final SummaryAndDescription split = splitSummary(body);
        final JavadocBlock.MetaTags metaTags
            = new JavadocBlock.MetaTags(parsedTags.since(), parsedTags.deprecated(), parsedTags.throwsTags());
        return new JavadocBlock(split.summary(), split.description(), parsedTags.params(), parsedTags.returns(),
            parsedTags.example(), metaTags);
    }

    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private static void partition(final String raw, final List<String> bodyLines, final List<RawTag> rawTags) {

        @Nullable
        List<String> currentTagLines = null;

        for (final String rawLine: raw.split("\n", -1)) {

            final String line = rawLine.stripLeading();

            if (line.startsWith("@")) {

                currentTagLines = new ArrayList<>();
                currentTagLines.add(line);
                rawTags.add(new RawTag(currentTagLines));
            } else if (currentTagLines != null) {

                currentTagLines.add(line);
            } else {

                bodyLines.add(line);
            }
        }
    }

    private static ParsedTags fold(final List<RawTag> rawTags) {

        final Map<String, String> params = new LinkedHashMap<>();
        final Map<String, String> throwsTags = new LinkedHashMap<>();
        @Nullable
        String returns = null;
        @Nullable
        String since = null;
        @Nullable
        String deprecated = null;
        @Nullable
        String example = null;

        for (final RawTag raw: rawTags) {

            final TagToken token = raw.tokenize();

            switch (token.tag()) {

                case TAG_PARAM -> putKeyed(params, token);
                case TAG_THROWS, TAG_EXCEPTION -> putKeyed(throwsTags, token);
                case TAG_RETURN -> returns = token.text();
                case TAG_SINCE -> since = token.text();
                case TAG_DEPRECATED -> deprecated = token.text();
                case TAG_EXAMPLE -> example = token.text();
                default -> {

                    // Unknown tag - intentionally dropped to keep generated artefacts tidy
                }
            }
        }
        return new ParsedTags(params, throwsTags, returns, since, deprecated, example);
    }

    private static void putKeyed(final Map<String, String> target, final TagToken token) {

        final String key = token.key();

        if (key != null && !key.isEmpty()) {

            target.put(key, token.text());
        }
    }

    private static String joinBody(final List<String> lines) {

        final StringBuilder out = new StringBuilder();
        boolean previousBlank = false;

        for (final String line: lines) {

            if (line.isBlank()) {

                if (out.length() > 0) {

                    out.append('\n');
                }
                previousBlank = true;
            } else {

                if (out.length() > 0 && !previousBlank) {

                    out.append(' ');
                }
                out.append(line.strip());
                previousBlank = false;
            }
        }
        return out.toString().strip();
    }

    private static SummaryAndDescription splitSummary(final String body) {

        if (body.isEmpty()) {

            return new SummaryAndDescription("", "");
        }
        final int paragraphBreak = body.indexOf('\n');
        final int sentenceEnd = findFirstSentenceEnd(body);
        final int cut = chooseCut(sentenceEnd, paragraphBreak);

        if (cut < 0) {

            return new SummaryAndDescription(body, "");
        }
        return new SummaryAndDescription(body.substring(0, cut).strip(), body.substring(cut).strip());
    }

    private static int chooseCut(final int sentenceEnd, final int paragraphBreak) {

        if (sentenceEnd >= 0 && (paragraphBreak < 0 || sentenceEnd < paragraphBreak)) {

            return sentenceEnd + 1;
        }

        if (paragraphBreak >= 0) {

            return paragraphBreak;
        }
        return -1;
    }

    private static int findFirstSentenceEnd(final String body) {

        for (int i = 0; i < body.length(); i++) {

            if (isSentenceEndAt(body, i)) {

                return i;
            }
        }
        return -1;
    }

    private static boolean isSentenceEndAt(final String body, final int index) {

        if (body.charAt(index) != PERIOD) {

            return false;
        }

        if (index + 1 != body.length() && !Character.isWhitespace(body.charAt(index + 1))) {

            return false;
        }
        return !isAbbreviationPeriod(body, index);
    }

    private static boolean isAbbreviationPeriod(final String body, final int periodIndex) {

        int start = periodIndex;

        while (start > 0 && !Character.isWhitespace(body.charAt(start - 1))) {

            start--;
        }
        final String token = body.substring(start, periodIndex + 1).toLowerCase(Locale.ROOT);
        return KNOWN_ABBREVIATIONS.contains(token);
    }

    private record SummaryAndDescription(String summary, String description) {}

    /**
     * Bundle of all fully-parsed standard tags plus the
     * framework-introduced {@code &#64;example} tag. Used as the
     * single return value from {@link #fold(List)}.
     *
     * @param params     ordered map of {@code &#64;param} entries
     * @param throwsTags ordered map of {@code &#64;throws} entries
     * @param returns    {@code &#64;return} body, or {@code null}
     * @param since      {@code &#64;since} body, or {@code null}
     * @param deprecated {@code &#64;deprecated} body, or {@code null}
     * @param example    {@code &#64;example} body, or {@code null}
     */
    private record ParsedTags(
        Map<String, String> params, Map<String, String> throwsTags, @Nullable String returns, @Nullable String since,
        @Nullable String deprecated, @Nullable String example) {}

    /**
     * One tag with its continuation lines, exactly as partitioned
     * from the source. Lazily tokenised to extract the tag head,
     * optional key, and joined text body.
     *
     * @param lines the tag head line followed by zero or more
     *              indented continuation lines
     */
    private record RawTag(List<String> lines) {

        TagToken tokenize() {

            final String head = lines.get(0);
            final int firstSpace = head.indexOf(' ');
            final String tag;
            final String headRest;

            if (firstSpace < 0) {

                tag = head;
                headRest = "";
            } else {

                tag = head.substring(0, firstSpace);
                headRest = head.substring(firstSpace + 1).strip();
            }

            if (TAG_PARAM.equals(tag) || TAG_THROWS.equals(tag) || TAG_EXCEPTION.equals(tag)) {

                return tokenizeKeyed(tag, headRest);
            }
            return new TagToken(tag, null, joinContinuation(headRest));
        }

        private TagToken tokenizeKeyed(final String tag, final String headRest) {

            final int keyEnd = headRest.indexOf(' ');

            if (keyEnd < 0) {

                return new TagToken(tag, headRest, joinContinuation(""));
            }
            return new TagToken(tag, headRest.substring(0, keyEnd), joinContinuation(headRest.substring(keyEnd + 1)));
        }

        private String joinContinuation(final String initial) {

            final StringBuilder builder = new StringBuilder(initial.strip());

            for (int i = 1; i < lines.size(); i++) {

                final String stripped = lines.get(i).strip();

                if (stripped.isEmpty()) {

                    continue;
                }

                if (builder.length() > 0) {

                    builder.append(' ');
                }
                builder.append(stripped);
            }
            return builder.toString();
        }
    }

    /**
     * A fully-tokenised tag: the {@code @tag} head, an optional
     * keyword (parameter name / exception type), and the joined
     * body text.
     *
     * @param tag  the {@code @}-prefixed tag token
     * @param key  the keyword for keyed tags ({@code @param},
     *             {@code @throws}, {@code @exception}); {@code null}
     *             otherwise
     * @param text the joined tag body, possibly empty
     */
    private record TagToken(String tag, @Nullable String key, String text) {}
}
