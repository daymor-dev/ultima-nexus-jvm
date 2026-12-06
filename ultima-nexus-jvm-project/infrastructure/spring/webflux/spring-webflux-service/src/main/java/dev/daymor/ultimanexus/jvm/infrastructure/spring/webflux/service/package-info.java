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
 * Provides reactive Spring service interfaces with non-blocking
 * transaction boundaries.
 *
 * <p>
 * Each interface here is the reactive peer of a blocking
 * {@code Service*} interface: it extends the matching reactive input port.
 * A reactive {@code @Service} bean implements one of these interfaces and
 * supplies the reactive output port. Write operations run in a transaction
 * opened inside their own chain through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service.ReactiveServiceTransactional},
 * never through {@code @Transactional}, which cannot reach inside a method
 * returning {@code java.util.concurrent.Flow.Publisher}; reads run without a
 * transaction.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import org.jspecify.annotations.NullMarked;
