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
 * Non-blocking managed-webhook registry and delivery.
 *
 * <p>
 * The reactive peers of the relational stores and the delivery pipeline, over
 * a reactive {@code DatabaseClient} and {@code WebClient}. They behave
 * identically to their blocking counterparts — same tenant isolation, same
 * retry schedule, same dead-lettering — because the behaviour belongs to the
 * feature rather than to the stack it runs on.
 * </p>
 *
 * <p>
 * Reactor types are used internally and converted at the port boundary, so
 * the published contracts stay on {@code java.util.concurrent.Flow} while the
 * implementations still compose naturally with the reactive clients.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook;

import org.jspecify.annotations.NullMarked;
