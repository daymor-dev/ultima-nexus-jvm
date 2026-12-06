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
 * Provides the web-layer exception and error types for the adapter layer.
 *
 * <p>
 * This package contains
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebException},
 * the base HTTP exception carrying status code and problem-type URI;
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException},
 * which adapts application-layer exceptions to the appropriate HTTP status;
 * and {@link dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebError},
 * an immutable problem-detail DTO conforming to RFC 9457.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.input.web.exception;

import org.jspecify.annotations.NullMarked;
