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
 * Spring Boot auto-configuration registering the framework's
 * application-wide CORS policy.
 *
 * <p>
 * The {@link dev.daymor.ultimanexus.jvm.configuration.spring.cors.CorsAutoConfig}
 * binds {@code ultima-nexus.cors.*} runtime properties onto a single
 * {@code CorsConfigurationSource} bean that Spring MVC consults for
 * every route. It is the substrate the per-entity
 * {@code @Secured(cors = @Cors(...))} overlay layers on top of, and
 * supports per-environment policies through Spring's standard
 * profile-specific property sources.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import org.jspecify.annotations.NullMarked;
