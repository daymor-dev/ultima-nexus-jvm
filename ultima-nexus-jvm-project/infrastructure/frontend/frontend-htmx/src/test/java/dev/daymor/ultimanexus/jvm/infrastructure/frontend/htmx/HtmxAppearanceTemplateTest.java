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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the appearance control in the shared layout.
 *
 * <p>
 * These render the real template rather than asserting on its source, because a Thymeleaf
 * condition that never matches is indistinguishable from a correct one when read.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxAppearanceTemplateTest {

    /**
     * The page rendered, which pulls in the layout the control lives in.
     *
     * <p>
     * A real page rather than the layout fragment fed by hand: the layout takes its header and
     * content as fragment expressions, so driving it directly means inventing them — and a test
     * that invents its own inputs proves less than one that renders what an application renders.
     * </p>
     */
    private static final String PAGE_TEMPLATE = "ultima-nexus-frontend/index";

    /** The word naming the choice as a whole. */
    private static final String APPEARANCE_LABEL = "Appearance";

    /** The word naming the device-following choice. */
    private static final String SYSTEM_NAME = "System";

    /** The word naming the always-light choice. */
    private static final String LIGHT_NAME = "Light";

    /** The word naming the always-dark choice. */
    private static final String DARK_NAME = "Dark";

    /** The token the device-following choice is carried as. */
    private static final String SYSTEM_TOKEN = "system";

    /** The token the always-dark choice is carried as. */
    private static final String DARK_TOKEN = "dark";

    /** The scheme a device-following choice resolves to. */
    private static final String FOLLOW_DEVICE_SCHEME = "light dark";

    /** The control the choice is offered through. */
    private static final String RADIO_INPUT = "type=\"radio\"";

    /** The names each appearance is offered under. */
    private static final Map<UiAppearance, String> NAMES
        = Map.of(UiAppearance.SYSTEM, SYSTEM_NAME, UiAppearance.LIGHT, LIGHT_NAME, UiAppearance.DARK, DARK_NAME);

    private static TemplateEngine engine() {

        final ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        final TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);

        return engine;
    }

    // A web context rather than a plain one: the layout's asset links are context-relative
    // (@{/...}), which Thymeleaf refuses to build without one -- so a plain context cannot render
    // this template at all, and the control under test lives in the layout.
    private static String render(final String appearanceToken, final String colorScheme) {

        final MockServletContext servletContext = new MockServletContext();
        final JakartaServletWebApplication application = JakartaServletWebApplication.buildApplication(servletContext);
        final WebContext context = new WebContext(
            application.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse()));
        context.setVariable("title", "Tickets");
        context.setVariable("unNav", List.of());
        context.setVariable("unAppearance", appearanceToken);
        context.setVariable("unColorScheme", colorScheme);
        context.setVariable("unAppearanceOptions", List.of(UiAppearance.values()));
        context.setVariable("unAppearanceNames", NAMES);
        context.setVariable("unAppearanceLabel", APPEARANCE_LABEL);
        context.setVariable("unLanguage", "ja-JP");

        return engine().process(PAGE_TEMPLATE, context);
    }

    // The meta tag must precede the stylesheets: a browser honours it before any CSS has loaded,
    // which is what paints the canvas in the right scheme instead of flashing white.
    @Test
    void shouldDeclareTheColorSchemeBeforeAnyStylesheet() {

        final String html = render(DARK_TOKEN, DARK_TOKEN);

        assertThat(html).contains("name=\"color-scheme\"").contains("content=\"dark\"");
        assertThat(html.indexOf("color-scheme")).isLessThan(html.indexOf("theme.css"));
    }

    @Test
    void shouldCarryTheChoiceOnTheDocumentSoTheStylesheetCanNarrowOnIt() {

        assertThat(render(DARK_TOKEN, DARK_TOKEN)).contains("data-un-appearance=\"dark\"");
        assertThat(render(SYSTEM_TOKEN, FOLLOW_DEVICE_SCHEME)).contains("data-un-appearance=\"system\"");
    }

    @Test
    void shouldOfferEveryAppearanceAndMarkTheChosenOne() {

        final String html = render(DARK_TOKEN, DARK_TOKEN);

        assertThat(html).contains("value=\"system\"")
            .contains("value=\"light\"")
            .contains("value=\"dark\"")
            .contains(SYSTEM_NAME)
            .contains(LIGHT_NAME)
            .contains(DARK_NAME);
        assertThat(html).as("the chosen entry has to come back checked or the control lies")
            .containsPattern("value=\"dark\"[^>]*checked");
    }

    // A radio group, not a toggle: a two-state control cannot express "follow the device" once
    // either side has been pressed, and the group needs its own name as well as each option's.
    @Test
    void shouldOfferTheChoiceAsRadiosRatherThanOneSwitch() {

        final String html = render(SYSTEM_TOKEN, FOLLOW_DEVICE_SCHEME);

        assertThat(html).contains(RADIO_INPUT).contains("<legend").contains(APPEARANCE_LABEL);
        assertThat(html).doesNotContain("type=\"checkbox\"");
    }

    @Test
    void shouldPostTheChoiceSoTheApplicationsCsrfProtectionCoversIt() {

        final String html = render(SYSTEM_TOKEN, FOLLOW_DEVICE_SCHEME);

        assertThat(html).contains("hx-post").contains("appearance=dark");
    }

    // The document's lang is what assistive technology picks its pronunciation from.
    @Test
    void shouldTellTheDocumentWhichLanguageItIsWrittenIn() {

        assertThat(render(SYSTEM_TOKEN, FOLLOW_DEVICE_SCHEME)).contains("lang=\"ja-JP\"");
    }

    @Test
    void shouldRenderNoControlWhenTheApplicationSuppliesNoAppearance() {

        final String html = render(null, FOLLOW_DEVICE_SCHEME);

        assertThat(html).doesNotContain("un-appearance\"").doesNotContain(RADIO_INPUT);
    }
}
