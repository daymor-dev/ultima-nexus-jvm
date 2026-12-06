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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JavadocText#toPlainText} covering inline
 * tag resolution, HTML stripping, entity decoding, and whitespace
 * collapse.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JavadocTextTest {

    /** Plain sentence reused across passthrough assertions. */
    private static final String COMPANY_SUMMARY = "Manages companies in the system.";

    /** Unknown entity reused across literal-passthrough assertions. */
    private static final String UNKNOWN_ENTITY = "Unknown &fizz; entity.";

    @Test
    void shouldReturnEmptyStringForEmptyInput() {

        assertThat(JavadocText.toPlainText("")).isEmpty();
    }

    @Test
    void shouldPassThroughPlainTextUnchanged() {

        assertThat(JavadocText.toPlainText(COMPANY_SUMMARY)).isEqualTo(COMPANY_SUMMARY);
    }

    @Test
    void shouldStripCodeInlineTag() {

        assertThat(JavadocText.toPlainText("Use {@code Optional.empty()} when missing."))
            .isEqualTo("Use Optional.empty() when missing.");
    }

    @Test
    void shouldStripLiteralInlineTag() {

        assertThat(JavadocText.toPlainText("Threshold is {@literal >} 5.")).isEqualTo("Threshold is > 5.");
    }

    @Test
    void shouldRenderLinkAsQualifiedReference() {

        assertThat(JavadocText.toPlainText("See {@link Company#getName}.")).isEqualTo("See Company.getName.");
    }

    @Test
    void shouldRenderSameClassLinkWithoutLeadingHash() {

        assertThat(JavadocText.toPlainText("Use {@link #findById} instead.")).isEqualTo("Use findById instead.");
    }

    @Test
    void shouldPreferLinkLabelWhenPresent() {

        assertThat(JavadocText.toPlainText("Refer to {@link Company#getName the name accessor}."))
            .isEqualTo("Refer to the name accessor.");
    }

    @Test
    void shouldRenderLinkplainLikeLink() {

        assertThat(JavadocText.toPlainText("See {@linkplain Foo#bar(int) the lookup}.")).isEqualTo("See the lookup.");
    }

    @Test
    void shouldRenderUnknownInlineTagAsBodyFallback() {

        assertThat(JavadocText.toPlainText("Hidden {@magic body kept} here.")).isEqualTo("Hidden body kept here.");
    }

    @Test
    void shouldStripFormattingHtmlTagsKeepingText() {

        assertThat(JavadocText.toPlainText("<em>Important</em> <strong>and</strong> <code>code</code>."))
            .isEqualTo("Important and code.");
    }

    @Test
    void shouldReplaceParagraphTagWithNewline() {

        assertThat(JavadocText.toPlainText("First paragraph.<p>Second paragraph.")).isEqualTo("""
                                                                                              First paragraph.
                                                                                              Second paragraph.""");
    }

    @Test
    void shouldReplaceBreakTagWithNewline() {

        assertThat(JavadocText.toPlainText("Line one.<br/>Line two.")).isEqualTo("Line one.\nLine two.");
    }

    @Test
    void shouldDecodeNamedEntities() {

        assertThat(JavadocText.toPlainText("AT&amp;T uses &lt;b&gt; tags &quot;loosely&quot;."))
            .isEqualTo("AT&T uses <b> tags \"loosely\".");
    }

    @Test
    void shouldDecodeDecimalNumericEntity() {

        assertThat(JavadocText.toPlainText("Copyright &#169; 2026.")).isEqualTo("Copyright © 2026.");
    }

    @Test
    void shouldDecodeHexadecimalNumericEntity() {

        assertThat(JavadocText.toPlainText("Bullet &#x2022; one.")).isEqualTo("Bullet • one.");
    }

    @Test
    void shouldLeaveUnknownEntityLiteral() {

        assertThat(JavadocText.toPlainText(UNKNOWN_ENTITY)).isEqualTo(UNKNOWN_ENTITY);
    }

    @Test
    void shouldCollapseHorizontalWhitespaceRuns() {

        assertThat(JavadocText.toPlainText("Many    spaces   between\twords.")).isEqualTo("Many spaces between words.");
    }

    @Test
    void shouldCollapseMultipleBlankLinesToSingleNewline() {

        assertThat(JavadocText.toPlainText("First.<p><p><p>Second.")).isEqualTo("First.\nSecond.");
    }

    @Test
    void shouldHandleCombinedConstructsRealisticDoc() {

        final String source = "Returns the {@link Company} for {@code id}.<p>Throws {@code EntityNotFoundException}"
            + " if absent. See <em>RFC&nbsp;7807</em>.";

        assertThat(JavadocText.toPlainText(source))
            .isEqualTo("Returns the Company for id.\nThrows EntityNotFoundException if absent. See RFC 7807.");
    }

    @Test
    void shouldExposePlainSummaryAndDescriptionViaBlock() {

        final JavadocBlock block
            = JavadocExtractor.parse("Use {@link Company#save}.\n\nThrows on {@code null}.\n\n@since 0.9.0\n");

        assertThat(block.plainSummary()).isEqualTo("Use Company.save.");
        assertThat(block.plainDescription()).isEqualTo("Throws on null.");
    }
}
