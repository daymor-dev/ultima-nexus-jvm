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
 * Spring Boot auto-configuration for the framework's token-bucket
 * rate limiting on the servlet stack: registers the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitInterceptor},
 * the default key resolver, the RFC 9457 problem-body writer, and the
 * route filter ahead of Spring Security. The
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider}
 * backend and the other stack-neutral beans come from the shared
 * rate-limit auto-configuration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.ratelimit;

import org.jspecify.annotations.NullMarked;
