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
 * Provides the reactive Spring WebFlux controller interfaces for the body-driven bulk write endpoints.
 *
 * <p>
 * Each interface here is the reactive peer of a blocking {@code MvcController*} interface in the bulk MVC
 * module and answers the same wire contract on the same {@code POST /entities/bulk} route: the envelope is a
 * {@code BulkRequest}, every item is validated before anything is written, each item reports its own outcome,
 * and the {@code Prefer:} header and the {@code ?dryRun} / {@code ?limit} query parameters mean what they mean
 * on the blocking stack. A client written against one stack, including the generated offline repository, works
 * against the other unchanged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import org.jspecify.annotations.NullMarked;
