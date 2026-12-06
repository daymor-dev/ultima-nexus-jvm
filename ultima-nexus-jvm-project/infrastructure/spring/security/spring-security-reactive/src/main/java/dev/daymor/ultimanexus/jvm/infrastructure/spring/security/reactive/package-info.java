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
 * Reads the acting principal on the reactive stack.
 *
 * <p>
 * The reactive peer of the servlet security adapters. A reactive request keeps
 * its security context on the Reactor context rather than on a thread, so the
 * thread-local accessor the servlet stack uses reports nobody; this package
 * supplies the implementation that reads the right carrier, leaving the
 * vendor-neutral seam and every one of its callers unchanged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive;

import org.jspecify.annotations.NullMarked;
