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
 * Auto-configuration for a reactive application's web-path layout.
 *
 * <p>
 * The reactive peer of the servlet-stack web-path auto-configuration. Mounts the
 * reactive REST API under a configurable prefix ({@code ultima-nexus.web
 * .api-prefix}, default {@code /api}) so the JSON API and the generated frontend
 * never share a path — the same URL space a servlet backend uses, so a mono-repo
 * that offers both mounts its API consistently either way.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.web.flux.path;

import org.jspecify.annotations.NullMarked;
