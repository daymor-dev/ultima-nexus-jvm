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

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JavadocExtractor} parser and
 * {@link Elements#getDocComment} integration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class JavadocExtractorTest {

    /** Fixture summary text reused in multiple assertions. */
    private static final String COMPANY_SUMMARY = "Manages companies in the system.";

    /** Fixture version string reused across {@code @since} assertions. */
    private static final String SINCE_VALUE = "0.9.0";

    /** Fixture payload reused across {@code @example} tag assertions. */
    private static final String EXAMPLE_VALUE = "marketing";

    /** Fixture body containing the {@code @example} tag reused across multiple assertions. */
    private static final String DOC_WITH_EXAMPLE = "A tag.\n\n@example marketing";

    @Test
    void shouldReturnEmptyWhenRawIsNull() {

        final JavadocBlock block = JavadocExtractor.parse(null);

        assertThat(block).isSameAs(JavadocBlock.EMPTY);
        assertThat(block.isEmpty()).isTrue();
    }

    @Test
    void shouldReturnEmptyWhenRawIsBlank() {

        final JavadocBlock block = JavadocExtractor.parse("   \n  \n  ");

        assertThat(block).isSameAs(JavadocBlock.EMPTY);
    }

    @Test
    void shouldExtractSummaryOnlyWhenNoDescriptionOrTags() {

        final JavadocBlock block = JavadocExtractor.parse(COMPANY_SUMMARY);

        assertThat(block.summary()).isEqualTo(COMPANY_SUMMARY);
        assertThat(block.description()).isEmpty();
        assertThat(block.isEmpty()).isFalse();
    }

    @Test
    void shouldSplitSummaryAndDescriptionAtFirstSentence() {

        final JavadocBlock block
            = JavadocExtractor.parse("Brief summary. This is the longer description that follows on the same line.");

        assertThat(block.summary()).isEqualTo("Brief summary.");
        assertThat(block.description()).isEqualTo("This is the longer description that follows on the same line.");
    }

    @Test
    void shouldSplitSummaryAndDescriptionAtParagraphBreakWhenNoSentenceBoundary() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          One-line summary with no period

                                                          And here is the description paragraph.""");

        assertThat(block.summary()).isEqualTo("One-line summary with no period");
        assertThat(block.description()).isEqualTo("And here is the description paragraph.");
    }

    @Test
    void shouldJoinMultiParagraphDescription() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          Summary line.

                                                          First paragraph of the description.

                                                          Second paragraph of the description.""");

        assertThat(block.summary()).isEqualTo("Summary line.");
        assertThat(block.description())
            .isEqualTo("First paragraph of the description.\nSecond paragraph of the description.");
    }

    @Test
    void shouldExtractAllStandardTagsWhenPresent() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          Finds a company by its identifier.

                                                          @param id the company identifier
                                                          @return the matching company, never null
                                                          @throws EntityNotFoundException when the id is unknown
                                                          @since 0.9.0
                                                          @deprecated use findByCode instead
                                                          """);

        assertThat(block.summary()).isEqualTo("Finds a company by its identifier.");
        assertThat(block.params()).containsExactly(entry("id", "the company identifier"));
        assertThat(block.returns()).isEqualTo("the matching company, never null");
        assertThat(block.throwsTags()).containsExactly(entry("EntityNotFoundException", "when the id is unknown"));
        assertThat(block.since()).isEqualTo(SINCE_VALUE);
        assertThat(block.deprecated()).isEqualTo("use findByCode instead");
    }

    @Test
    void shouldPreserveParamOrderFromSource() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          Multi-arg method.

                                                          @param zebra last alphabetically but first in source
                                                          @param alpha second in source
                                                          @param mango third in source
                                                          """);

        assertThat(block.params().keySet()).containsExactly("zebra", "alpha", "mango");
    }

    @Test
    void shouldJoinMultiLineTagContinuation() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          Summary.

                                                          @param payload the request body. The body is parsed
                                                                         lazily and the framework only validates
                                                                         its top-level shape until the service runs.
                                                          """);

        assertThat(block.params().get("payload")).isEqualTo("the request body. The body is parsed lazily and the "
            + "framework only validates its top-level shape until the service runs.");
    }

    @Test
    void shouldTreatExceptionAsAliasForThrows() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          Summary.

                                                          @exception IllegalStateException when the cache is cold
                                                          """);

        assertThat(block.throwsTags()).containsExactly(entry("IllegalStateException", "when the cache is cold"));
    }

    @Test
    void shouldDropUnknownTags() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          Summary.

                                                          @author Someone
                                                          @see Other
                                                          @since 0.9.0
                                                          """);

        assertThat(block.since()).isEqualTo(SINCE_VALUE);
        assertThat(block.params()).isEmpty();
        assertThat(block.throwsTags()).isEmpty();
        assertThat(block.returns()).isNull();
        assertThat(block.deprecated()).isNull();
    }

    @Test
    void shouldReturnEmptyBlockForTagOnlyCommentWithNoSummary() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          @since 0.9.0
                                                          """);

        assertThat(block.summary()).isEmpty();
        assertThat(block.description()).isEmpty();
        assertThat(block.since()).isEqualTo(SINCE_VALUE);
        assertThat(block.isEmpty()).isFalse();
    }

    @Test
    void shouldKeepEmptyTextForTagWithKeyOnly() {

        final JavadocBlock block = JavadocExtractor.parse("""
                                                          Summary.

                                                          @param id
                                                          @return
                                                          """);

        assertThat(block.params().get("id")).isEmpty();
        assertThat(block.returns()).isEmpty();
    }

    @Test
    void shouldReadSummaryAndSinceWhenCommentIsPresent() {

        final JavadocBlock block = JavadocExtractor.parse("Read via the host compiler.\n\n@since 0.9.0\n");

        assertThat(block.summary()).isEqualTo("Read via the host compiler.");
        assertThat(block.since()).isEqualTo(SINCE_VALUE);
    }

    @Test
    void shouldReturnEmptyWhenNoCommentIsPresent() {

        final JavadocBlock block = JavadocExtractor.parse(null);

        assertThat(block).isSameAs(JavadocBlock.EMPTY);
    }

    @Test
    void shouldNotSplitOnPeriodInsideKnownAbbreviation() {

        final JavadocBlock block
            = JavadocExtractor.parse("Pluralises a noun, e.g. company becomes companies. Use sparingly.");

        assertThat(block.summary()).isEqualTo("Pluralises a noun, e.g. company becomes companies.");
        assertThat(block.description()).isEqualTo("Use sparingly.");
    }

    @Test
    void shouldNotSplitOnPeriodInsideTitleAbbreviation() {

        final JavadocBlock block = JavadocExtractor.parse("Owner is Dr. Smith. Manages the lab.");

        assertThat(block.summary()).isEqualTo("Owner is Dr. Smith.");
        assertThat(block.description()).isEqualTo("Manages the lab.");
    }

    @Test
    void shouldNotSplitOnPeriodInsideMultiPartAbbreviation() {

        final JavadocBlock block = JavadocExtractor.parse("Compliant with U.S.A. regulations. Updated quarterly.");

        assertThat(block.summary()).isEqualTo("Compliant with U.S.A. regulations.");
        assertThat(block.description()).isEqualTo("Updated quarterly.");
    }

    @Test
    void shouldStillSplitOnRealSentenceEndAfterAbbreviationParagraph() {

        final JavadocBlock block = JavadocExtractor.parse("First sentence i.e. opening line. Second sentence.");

        assertThat(block.summary()).isEqualTo("First sentence i.e. opening line.");
        assertThat(block.description()).isEqualTo("Second sentence.");
    }

    @Test
    void shouldRejectMutationOfParamsMap() {

        final JavadocBlock block = JavadocExtractor.parse("Summary.\n\n@param id the id");

        assertThat(block.params()).containsExactly(entry("id", "the id"));
        assertThatThrownBy(() -> block.params().put("other", "x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> block.throwsTags().put("X", "y")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldExtractFrameworkExampleTag() {

        final JavadocBlock block = JavadocExtractor.parse(DOC_WITH_EXAMPLE);

        assertThat(block.example()).isEqualTo(EXAMPLE_VALUE);
        assertThat(block.summary()).isEqualTo("A tag.");
    }

    @Test
    void shouldReturnNullExampleWhenTagAbsent() {

        final JavadocBlock block = JavadocExtractor.parse("A tag with no example.");

        assertThat(block.example()).isNull();
    }

    @Test
    void shouldJoinMultilineExampleBody() {

        final JavadocBlock block = JavadocExtractor.parse("A tag.\n\n@example {\n  \"name\": \"alpha\"\n}");

        assertThat(block.example()).isEqualTo("{ \"name\": \"alpha\" }");
    }

    @Test
    void shouldReportEmptyWhenOnlyExampleTagPresent() {

        final JavadocBlock block = JavadocExtractor.parse("@example " + EXAMPLE_VALUE);

        assertThat(block.example()).isEqualTo(EXAMPLE_VALUE);
        assertThat(block.isEmpty()).isFalse();
    }

    private static Map.Entry<String, String> entry(final String key, final String value) {

        return Map.entry(key, value);
    }
}
