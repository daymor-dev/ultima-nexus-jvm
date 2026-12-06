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
 * Provides the reactive output ports for the application layer.
 *
 * <p>
 * These interfaces are the reactive peers of the blocking output ports:
 * each operation returns a {@link java.util.concurrent.Flow.Publisher}
 * instead of a materialised value, so a non-blocking persistence adapter
 * can fulfil them without occupying a thread. {@code Flow.Publisher} is
 * the JDK-native Reactive Streams contract, so the application layer
 * stays free of any reactive library — an infrastructure adapter built on
 * Project Reactor, RxJava, or another implementation bridges its own
 * publisher type to {@code Flow.Publisher} at the boundary.
 * </p>
 *
 * <p>
 * Cardinality is expressed by convention: a single-result port emits zero
 * or one element (empty meaning "not found"); a stream port emits zero or
 * more elements; a completion-only port (delete) emits no element and
 * signals completion.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import org.jspecify.annotations.NullMarked;
