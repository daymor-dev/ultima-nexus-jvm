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
 * Vendor-neutral contracts for the framework's generated frontend.
 *
 * <p>
 * Defines the framework-agnostic UI model a frontend generator produces and a
 * rendering backend consumes, kept deliberately free of any Vaadin, htmx, or
 * Compose type so the same model renders unchanged on every backend.
 * </p>
 *
 * <p>
 * The model separates two concerns into distinct layers. The
 * <strong>frontend-logic</strong> layer — the "what" — is
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction} together
 * with the accessor seams
 * ({@link dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor}
 * and its siblings), which describe the operations a screen offers and the
 * ports it reads and mutates data through. The <strong>UI/UX</strong> layer —
 * the "how" — is
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme}, a neutral
 * token vocabulary each backend maps onto its own theming mechanism. The two
 * evolve independently: a theme swap needs no logic regeneration, and a logic
 * change needs no theme rewrite.
 * </p>
 *
 * <p>
 * The accessors are the data-source seam that keeps monorepo and multi-repo
 * apps clean. The same screen binds against the in-process input ports when the
 * frontend ships beside the backend, and against the generated typed client
 * over HTTP when it does not. Neither shape names a rendering-backend type, so
 * a renderer chooses how a screen fetches and mutates data without the contract
 * changing.
 * </p>
 *
 * <p>
 * The per-screen structure a renderer emits — routes, fields, and their types —
 * is resolved by the annotation processor at build time rather than declared
 * here, because a generator needs the real field types to emit typed code. This
 * package holds only what both the generator and the running application need
 * to agree on.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.ui;

import org.jspecify.annotations.NullMarked;
