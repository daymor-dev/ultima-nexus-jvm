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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the anti-forgery header every htmx request of a page carries.
 *
 * <p>
 * Rendered rather than read, because a condition that never matches looks
 * exactly like a correct one in the template source. The token is supplied the
 * way Spring Security supplies it to a view: as the {@code _csrf} request
 * attribute, present only while the chain protects against forgery.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxCsrfTemplateTest {

    /** A page, which pulls in the layout the header is declared on. */
    private static final String PAGE_TEMPLATE = "ultima-nexus-frontend/index";

    /** The header Spring Security reads the token from. */
    private static final String HEADER_NAME = "X-CSRF-TOKEN";

    /** The token the page was rendered with. */
    private static final String TOKEN = "masked-token-value";

    private static String render(final @Nullable CsrfTokenStandIn csrf) {

        final MockServletContext servletContext = new MockServletContext();
        final JakartaServletWebApplication application = JakartaServletWebApplication.buildApplication(servletContext);
        final WebContext context = new WebContext(
            application.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse()));
        context.setVariable("title", "Notes");
        context.setVariable("unNav", List.of());
        context.setVariable("_csrf", csrf);

        return ShippedTemplates.engine().process(PAGE_TEMPLATE, context);
    }

    @Test
    void shouldSendTokenWithEveryHtmxRequestWhenChainProtectsAgainstForgery() {

        final String html = render(new CsrfTokenStandIn(HEADER_NAME, TOKEN));

        assertThat(html).contains("hx-headers=").contains(HEADER_NAME).contains(TOKEN);
    }

    @Test
    void shouldSendNoTokenWhenChainKeepsNoSession() {

        assertThat(render(null)).doesNotContain("hx-headers");
    }

    /**
     * Stands in for Spring Security's {@code CsrfToken}, which this module does
     * not depend on: the template reads only these two properties.
     */
    public static final class CsrfTokenStandIn {

        /** The header the token is sent in. */
        private final String headerName;

        /** The token. */
        private final String token;

        CsrfTokenStandIn(final String header, final String value) {

            this.headerName = header;
            this.token = value;
        }

        /**
         * The header the token is sent in.
         *
         * @return The header name.
         */
        public String getHeaderName() {

            return headerName;
        }

        /**
         * The token.
         *
         * @return The token.
         */
        public String getToken() {

            return token;
        }
    }
}
