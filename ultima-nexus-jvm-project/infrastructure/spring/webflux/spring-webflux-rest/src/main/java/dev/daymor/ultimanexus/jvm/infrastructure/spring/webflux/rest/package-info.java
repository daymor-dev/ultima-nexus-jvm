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
 * Provides reactive Spring WebFlux controller interfaces for REST
 * endpoints.
 *
 * <p>
 * Each interface here is the reactive peer of a blocking
 * {@code MvcController*} interface. A reactive {@code @RestController}
 * implements one of these interfaces, supplies the matching reactive input
 * port (typically a reactive {@code @Service}) and the request/response
 * mapping functions, and the default endpoint method bridges the port's
 * {@code java.util.concurrent.Flow.Publisher} result to Reactor — through
 * {@code ReactorFlow}, which keeps the request's Reactor context — to build a
 * {@code Mono<ResponseEntity<?>>} (single resources) or a
 * {@code Flux} (collection streaming). Reactor types are confined to this
 * web-boundary layer; the ports themselves stay framework-neutral over the
 * JDK {@code Flow} contract.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import org.jspecify.annotations.NullMarked;
