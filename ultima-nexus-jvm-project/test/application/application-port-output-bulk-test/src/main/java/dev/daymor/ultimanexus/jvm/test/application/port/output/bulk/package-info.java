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
 * Vendor-neutral test contracts for bulk-side output port
 * implementations.
 *
 * <p>
 * Provides test interfaces that verify
 * {@code OutputPortSaveAll}, {@code OutputPortUpdateAll},
 * {@code OutputPortDeleteAllById}, and
 * {@code OutputPortPatchAll} implementations against any
 * persistence backend (Spring Data JPA, jOOQ, JDBC, in-memory
 * fakes). Each contract asserts the encounter-order guarantee
 * and the single-round-trip semantics through observable
 * outcomes — the wire-level round-trip count is the
 * persistence-tier integration test's concern, not this
 * vendor-neutral contract.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.application.port.output.bulk;

import org.jspecify.annotations.NullMarked;
