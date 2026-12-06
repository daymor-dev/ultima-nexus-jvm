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
 * Relational implementation of the saga log, making saga recovery real.
 *
 * <p>
 * The in-memory default loses its records with the process, which is
 * exactly the moment a saga most needs them: a coordinator that died
 * mid-transaction left work committed in other services and nothing
 * knowing about it. Persisting each transition to the shared
 * {@code saga_log} tables is what turns that from silent inconsistency
 * into a saga a restarted application can finish or unwind.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.saga.jpa;

import org.jspecify.annotations.NullMarked;
