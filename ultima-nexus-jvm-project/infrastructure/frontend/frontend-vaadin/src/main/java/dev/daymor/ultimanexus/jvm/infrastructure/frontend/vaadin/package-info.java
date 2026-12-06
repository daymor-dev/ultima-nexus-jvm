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
 * The Vaadin Flow rendering backend for the generated frontend.
 *
 * <p>
 * Carries the reusable, hand-written runtime a generated Vaadin frontend builds
 * on, so the generated per-entity code stays thin. The base views
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.AbstractEntityListView}
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.AbstractEntityFormView}
 * own all the {@code Grid} and {@code FormLayout} rendering, driven through the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor}
 * seam that keeps them agnostic of whether the data is reached in-process or over
 * the typed client. The
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.MainLayout}
 * gives every generated view a shared navigation shell, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.VaadinThemeSupport}
 * maps the neutral theme onto Lumo custom properties — the Vaadin realisation of
 * the separate UI/UX layer.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import org.jspecify.annotations.NullMarked;
