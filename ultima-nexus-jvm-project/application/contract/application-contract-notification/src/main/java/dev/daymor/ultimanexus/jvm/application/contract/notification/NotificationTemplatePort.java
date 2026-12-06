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

package dev.daymor.ultimanexus.jvm.application.contract.notification;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Outbound port the notification adapter calls to render a named
 * template into a notification's subject and bodies.
 *
 * <p>
 * The seam that keeps templates out of the core, mirroring the way
 * prompts stay out of the AI contracts. A send names a logical template
 * and supplies a model; the active backend resolves that name — to a
 * Thymeleaf view, a plain string bundle, or a template hosted by the
 * mail provider — and returns a {@link RenderedTemplate}. No
 * template-engine type appears in this contract, so the engine is
 * swappable without touching generated code.
 * </p>
 *
 * <p>
 * Templating is most valuable for mail but is not mail-specific: any
 * channel can render its body from a template, and the same logical name
 * may resolve to a different rendering per channel.
 * </p>
 *
 * {@snippet :
 * NotificationTemplatePort templatePort = ...;
 *
 * RenderedTemplate rendered = templatePort.render("welcome", Map.of("name", "Ada"));
 * }
 *
 * @author Malcolm Rozé
 * @see    RenderedTemplate
 * @see    NotificationPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface NotificationTemplatePort {

    /**
     * Renders the named template against the given model.
     *
     * @param  templateRef           the logical template name, never
     *                               {@code null}.
     * @param  model                 the values the template is
     *                               rendered against, keyed by
     *                               variable name; never {@code null},
     *                               possibly empty.
     * @return                       the rendered subject and bodies,
     *                               never {@code null}.
     * @throws NotificationException when the template cannot be
     *                               resolved or fails to render.
     */
    RenderedTemplate render(String templateRef, Map<String, @Nullable Object> model);
}
