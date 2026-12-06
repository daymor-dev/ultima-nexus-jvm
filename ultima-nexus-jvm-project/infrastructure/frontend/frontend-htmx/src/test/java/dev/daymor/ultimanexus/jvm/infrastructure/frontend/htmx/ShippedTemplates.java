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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Properties;

import org.thymeleaf.TemplateEngine;
import org.thymeleaf.messageresolver.StandardMessageResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * A template engine rendering the shipped templates with the shipped bundle, as the
 * template tests need it.
 *
 * <p>
 * The bundle is loaded as the default messages because the framework's bundle is
 * not a per-template properties file beside the template, which is what Thymeleaf
 * looks for by default. Without it every keyed label renders empty — a rendering
 * bug these tests must be able to see.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ShippedTemplates {

    private ShippedTemplates() {

        // Not instantiable
    }

    /**
     * Builds the engine.
     *
     * @return an engine resolving {@code templates/*.html} from the classpath.
     */
    static TemplateEngine engine() {

        final ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        final TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        engine.setMessageResolver(shippedMessages());

        return engine;
    }

    private static StandardMessageResolver shippedMessages() {

        final Properties messages = new Properties();

        try (InputStream stream
            = Thread.currentThread().getContextClassLoader().getResourceAsStream("ultima-nexus-messages.properties");
            Reader reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {

            messages.load(reader);
        } catch (final IOException unreadable) {

            throw new IllegalStateException("shipped bundle is unreadable", unreadable);
        }
        final StandardMessageResolver resolver = new StandardMessageResolver();
        resolver.setDefaultMessages(messages);

        return resolver;
    }
}
