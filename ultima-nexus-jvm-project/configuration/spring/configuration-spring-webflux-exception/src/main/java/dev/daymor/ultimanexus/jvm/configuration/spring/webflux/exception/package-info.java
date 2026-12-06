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
 * Auto-configuration for reactive WebFlux exception handling.
 *
 * <p>
 * Registers the reactive {@code @RestControllerAdvice} that maps the
 * framework's {@code BaseException} subclasses to RFC 9457 problem-detail
 * responses on the non-blocking WebFlux stack, gated on the reactive
 * dispatcher and backing off to an application-supplied handler.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.exception;

import org.jspecify.annotations.NullMarked;
