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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

/**
 * Flushes the store session after each item of a bulk request, so a constraint violation a store defers to commit is
 * raised against the item that caused it.
 *
 * <p>
 * A store that writes through at once (Spring Data JDBC, jOOQ, R2DBC) needs none and declares none. The JPA
 * configuration declares one that flushes the shared entity manager and translates its exceptions into Spring's
 * {@code DataAccessException}, which the executor records as that item's failure.
 * </p>
 *
 * {@snippet :
 *
 * BulkItemFlush flush = () -> entityManager.flush();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface BulkItemFlush extends Runnable {}
