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
 * The one crossing between Project Reactor and {@link java.util.concurrent.Flow}.
 *
 * <p>
 * The framework's reactive ports speak {@code Flow.Publisher} so the
 * application layer names no reactive library, while everything that
 * implements or drives them is written with Reactor. Every value that rides a
 * Reactor subscription — the reactive transaction, the security context, a
 * tenant — has to survive the trip across that type, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow}
 * is the only conversion that lets it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow;

import org.jspecify.annotations.NullMarked;
