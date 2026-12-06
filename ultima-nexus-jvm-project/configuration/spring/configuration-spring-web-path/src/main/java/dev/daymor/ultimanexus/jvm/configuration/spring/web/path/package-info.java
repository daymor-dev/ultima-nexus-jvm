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
 * The transport-neutral web-path configuration shared by every stack.
 *
 * <p>
 * Holds where the REST API mounts, with no dependency on Spring MVC or WebFlux,
 * so the servlet and reactive path auto-configurations, the security filter
 * chain, and the hypermedia link builder can all read one source of truth
 * without any of them deciding the consumer's web-application type.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.web.path;

import org.jspecify.annotations.NullMarked;
