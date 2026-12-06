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

package dev.daymor.ultimanexus.jvm.processor.java.spring.ai;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PromptTemplateRenderer} — literal, placeholder, and
 * mixed templates rendered into string-concatenation expressions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PromptTemplateRendererTest {

    /** The model variable getters are rendered against. */
    private static final String MODEL = "model";

    @Test
    void shouldRenderGetterWhenTemplateHasPlaceholder() {

        final String code = PromptTemplateRenderer.render("Summarize: {body}", MODEL).toString();

        assertThat(code).isEqualTo("\"Summarize: \" + model.getBody()");
    }

    @Test
    void shouldRenderSingleLiteralWhenTemplateHasNoPlaceholder() {

        final String code = PromptTemplateRenderer.render("Classify this", MODEL).toString();

        assertThat(code).isEqualTo("\"Classify this\"");
    }

    @Test
    void shouldRenderEmptyLiteralWhenTemplateIsEmpty() {

        final String code = PromptTemplateRenderer.render("", MODEL).toString();

        assertThat(code).isEqualTo("\"\"");
    }

    @Test
    void shouldJoinMultiplePlaceholdersWhenTemplateMixesFields() {

        final String code = PromptTemplateRenderer.render("{title} by {author}", MODEL).toString();

        assertThat(code).isEqualTo("model.getTitle() + \" by \" + model.getAuthor()");
    }
}
