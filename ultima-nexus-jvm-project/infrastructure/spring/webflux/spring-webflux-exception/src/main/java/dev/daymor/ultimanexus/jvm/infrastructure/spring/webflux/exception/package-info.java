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
 * Reactive Spring WebFlux exception handling.
 *
 * <p>
 * Provides the reactive {@code @RestControllerAdvice} that maps the
 * framework's {@code BaseException} subclasses to RFC 9457 problem-detail
 * responses with the correct HTTP status on the non-blocking WebFlux stack —
 * the reactive peer of the blocking MVC exception handler, which cannot load
 * on a reactive classpath because it extends the Servlet-only
 * {@code ResponseEntityExceptionHandler}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.exception;

import org.jspecify.annotations.NullMarked;
