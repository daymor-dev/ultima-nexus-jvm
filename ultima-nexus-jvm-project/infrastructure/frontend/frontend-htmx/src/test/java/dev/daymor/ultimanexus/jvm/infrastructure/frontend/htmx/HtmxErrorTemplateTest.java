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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFailure;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shipped error template.
 *
 * <p>
 * Rendering it is the only way to tell a working condition from one that never
 * matches: the template reads an already-translated sentence from the model
 * rather than calling the enum, and a stale expression naming
 * {@code unFailure.message()} would still compile, still pass a unit test on the
 * advice, and silently show English to every reader.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxErrorTemplateTest {

    /** The fragment within the error template, selected so no layout is resolved. */
    private static final String FAILURE_FRAGMENT = "failure";

    /** A translation standing in for whatever an application supplies. */
    private static final String TRANSLATED = "問題が発生しました。もう一度お試しください。";

    /**
     * The path a retry repeats.
     */
    private static final String RETRY_PATH = "/ui/depots";

    // A web context, not a plain one: the template resolves its links with @{...}, which needs a
    // request to resolve against — and rendering it any other way would not be rendering the page
    // a person actually sees.
    private static String render(final UiFailure failure, final String message) {

        final WebContext context
            = new WebContext(JakartaServletWebApplication.buildApplication(new MockServletContext())
                .buildExchange(new MockHttpServletRequest(), new MockHttpServletResponse()));
        context.setVariable(HtmxErrorAdvice.FAILURE_KEY, failure);
        context.setVariable(HtmxErrorAdvice.MESSAGE_KEY, message);
        context.setVariable(HtmxErrorAdvice.RETRY_PATH_KEY, RETRY_PATH);

        return ShippedTemplates.engine().process(HtmxErrorAdvice.ERROR_VIEW, Set.of(FAILURE_FRAGMENT), context);
    }

    // The point of the whole mechanism: the page shows what the resolver produced, not what the
    // enum says. Asserting a non-English string is what proves the template reads the model.
    @Test
    void shouldShowTheTranslatedSentenceRatherThanTheEnumWording() {

        final String html = render(UiFailure.UNKNOWN, TRANSLATED);

        assertThat(html).contains(TRANSLATED).doesNotContain(UiFailure.UNKNOWN.message());
    }

    @Test
    void shouldOfferTheRetryOnlyWhenRepeatingCouldHelp() {

        final String retriable = render(UiFailure.SERVER_ERROR, UiFailure.SERVER_ERROR.message());
        final String terminal = render(UiFailure.FORBIDDEN, UiFailure.FORBIDDEN.message());

        assertThat(retriable).contains(RETRY_PATH);
        assertThat(terminal).doesNotContain(RETRY_PATH);
    }

    @Test
    void shouldMarkTheFailureForAssistiveTechnology() {

        final String html = render(UiFailure.UNKNOWN, UiFailure.UNKNOWN.message());

        assertThat(html).contains("role=\"alert\"");
    }
}
