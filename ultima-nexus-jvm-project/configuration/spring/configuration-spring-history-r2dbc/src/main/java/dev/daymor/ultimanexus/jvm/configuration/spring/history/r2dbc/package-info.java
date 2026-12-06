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
 * Reactive R2DBC audit-history auto-configuration.
 *
 * <p>
 * Holds {@code R2dbcHistoryAutoConfig}, which wires the reactive audit-trail
 * store, the reactive recording bridge, the schema initializer, and the
 * disclosing reactive read port, so a WebFlux application records and reads
 * its audit trail over R2DBC without hand-wiring.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.history.r2dbc;

import org.jspecify.annotations.NullMarked;
