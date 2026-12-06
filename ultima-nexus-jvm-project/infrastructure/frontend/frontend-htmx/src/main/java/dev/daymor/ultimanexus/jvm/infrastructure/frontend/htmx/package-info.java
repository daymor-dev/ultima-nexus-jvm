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

/**
 * The htmx + Thymeleaf rendering backend for the generated frontend.
 *
 * <p>
 * Carries the reusable runtime a generated htmx frontend builds on. A generated
 * {@code {Entity}HtmxController} maps its routes and delegates model
 * construction to
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxViewSupport},
 * which turns an entity list and its
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxColumn}s or
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxField}s into
 * the model for the shared Thymeleaf list and form fragments — so no
 * entity-specific templates are needed. Data is reached through the neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor}
 * seam, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxThemeSupport}
 * maps the neutral theme onto CSS variables — the htmx realisation of the
 * separate UI/UX layer.
 * </p>
 *
 * <p>
 * This backend serves server-rendered list, form, and content pages within its
 * ceiling. Views that require rich stateful interaction beyond server-rendered
 * fragments are the Vaadin backend's responsibility; the generator declares them
 * unsupported here rather than approximating them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import org.jspecify.annotations.NullMarked;
