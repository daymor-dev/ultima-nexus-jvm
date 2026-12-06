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
 * Functional-test support for the outbound HTTP boundary.
 *
 * <p>
 * A generated functional test runs the whole application, so an entity whose
 * writes call a downstream service through {@code @CallHttp} would otherwise
 * need that service listening. This package substitutes the neutral
 * {@code HttpClientPort} with a recording stub, leaving every generated layer
 * running for real and replacing only the socket — the same treatment
 * {@code PostgresContainerTestConfig} gives the database boundary.
 * </p>
 *
 * <p>
 * An entity whose writes call a downstream service reactively through
 * {@code @CallHttpReactive} is proven against a real one instead:
 * {@link HttpDownstreamTestConfig} starts an {@link HttpDownstream} and resolves
 * every logical service to it, so the application's own reactive client sends
 * each call over a socket, and {@link FTHttpDownstreamTest} asserts an accepted
 * write reaches the service while a refused one is refused to the caller.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.http;

import org.jspecify.annotations.NullMarked;
