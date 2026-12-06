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
 * Auto-configuration for the application's web-path layout.
 *
 * <p>
 * Mounts the REST API under a configurable prefix ({@code ultima-nexus.web
 * .api-prefix}, default {@code /api}) so the JSON API and the generated frontend
 * never share a path. The resolved prefix is the single source the framework's
 * security rules and hypermedia links also read, so the API surface stays
 * consistent across all three.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.path;

import org.jspecify.annotations.NullMarked;
