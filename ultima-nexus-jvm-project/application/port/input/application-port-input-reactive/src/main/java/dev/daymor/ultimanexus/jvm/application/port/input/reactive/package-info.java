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
 * Reactive use-case input ports over
 * {@link java.util.concurrent.Flow.Publisher}.
 *
 * <p>
 * Each interface is the reactive peer of a blocking input port: it exposes
 * a {@code getReactiveOutputPortX()} accessor and a {@code default} method
 * that delegates to the matching reactive output port, so a generated
 * reactive application service becomes a thin set of accessor
 * implementations. Every method returns a {@code Flow.Publisher} — the
 * JDK-native Reactive Streams contract — so the reactive core depends on no
 * web or persistence framework and no reactive library. Cardinality follows
 * the same convention as the reactive output ports: single-result reads and
 * writes emit zero-or-one element, stream reads emit zero-or-more, and a
 * delete completes without emitting.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import org.jspecify.annotations.NullMarked;
