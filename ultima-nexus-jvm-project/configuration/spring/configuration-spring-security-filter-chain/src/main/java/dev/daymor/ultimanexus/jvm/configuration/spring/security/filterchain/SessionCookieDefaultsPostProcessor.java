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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Ships the framework's session-cookie default: {@code SameSite=Lax} on both
 * stacks.
 *
 * <p>
 * The chain keeps a session whenever an interactive sign-in is configured, and
 * that session lives in a cookie the browser attaches on its own. Stating
 * {@code Lax} rather than leaving it to each browser's default keeps the
 * cookie off cross-site sub-requests and form posts everywhere, including in
 * browsers whose default is still to send it. It is defence in depth: the
 * anti-forgery token the chain requires on state-changing requests carried by
 * the session is the control. {@code Strict} is not the default because it
 * would also withhold the cookie from the provider's redirect back into the
 * application after a sign-in.
 * </p>
 *
 * <p>
 * The values are registered at {@link Ordered#LOWEST_PRECEDENCE the lowest
 * precedence}, so any value the application sets — in
 * {@code application.properties}, an environment variable or a profile — wins.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories — no application code needed.
 * // Override with: server.servlet.session.cookie.same-site = strict
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SessionCookieDefaultsPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the defaults are registered in the environment. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusSessionCookieDefaults";

    /** Spring Boot's servlet session-cookie {@code SameSite} property. */
    public static final String SERVLET_SAME_SITE_PROPERTY = "server.servlet.session.cookie.same-site";

    /** Spring Boot's reactive session-cookie {@code SameSite} property. */
    public static final String REACTIVE_SAME_SITE_PROPERTY = "server.reactive.session.cookie.same-site";

    /** The {@code SameSite} value shipped. */
    private static final String LAX = "lax";

    /** The defaults. */
    private static final Map<String, Object> DEFAULTS
        = Map.of(SERVLET_SAME_SITE_PROPERTY, LAX, REACTIVE_SAME_SITE_PROPERTY, LAX);

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, DEFAULTS));
    }

    @Override
    public int getOrder() {

        // Run last so a post-processor adding a higher-precedence source still overrides these defaults.
        return LOWEST_PRECEDENCE;
    }
}
