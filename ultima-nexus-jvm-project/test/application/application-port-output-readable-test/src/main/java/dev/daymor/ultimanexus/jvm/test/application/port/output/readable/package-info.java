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
 * Vendor-neutral test contracts for read-side output port
 * implementations.
 *
 * <p>
 * Provides test interfaces that verify
 * {@code OutputPortFindById}, {@code OutputPortExistsById}, and
 * {@code OutputPortLoadVersionSnapshot} implementations against
 * any persistence backend (Spring Data JPA, jOOQ, JDBC, in-memory
 * fakes). Implement these interfaces in your test class and
 * supply the template methods that return a populated port plus
 * the fixture identifiers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.application.port.output.readable;

import org.jspecify.annotations.NullMarked;
