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
 * Wire-level emission of the RFC 9745 {@code Deprecation}, RFC 8594 {@code Sunset} and RFC 8288
 * {@code Link; rel="successor-version"} response headers on the reactive stack, through a
 * {@link org.springframework.web.server.WebFilter} reading the {@code @DeprecatedApi} marker the framework's code
 * generator stamps on every reactive controller whose entity carries {@code @ApiMeta(deprecated = true)}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation;

import org.jspecify.annotations.NullMarked;
