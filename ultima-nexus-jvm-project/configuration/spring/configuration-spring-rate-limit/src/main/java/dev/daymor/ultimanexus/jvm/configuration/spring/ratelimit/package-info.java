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
 * Stack-neutral Spring Boot auto-configuration for the framework's
 * token-bucket rate limiting: binds {@code ultima-nexus.rate-limit.*},
 * and registers the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider}
 * backend selected by {@code ultima-nexus.rate-limit.backend} — a
 * Caffeine cache by default, or a shared Redis store over Bucket4j's
 * Lettuce proxy manager — together with the trusted-proxy rule, the
 * route limits and the throttle cap.
 *
 * <p>
 * The Spring MVC and WebFlux auto-configurations build on these beans
 * and add only their own enforcement points, so this package never
 * brings a servlet or reactive type onto the classpath.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit;

import org.jspecify.annotations.NullMarked;
