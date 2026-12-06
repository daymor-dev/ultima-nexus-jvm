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
 * Defines the read-side contracts for the application layer.
 *
 * <p>
 * This package contains the irreducible read-side capabilities
 * of the Ultima Nexus hexagonal architecture:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.readable.Readable}
 * — find-by-ID.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.readable.Existable}
 * — exists-by-ID.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.readable.Countable}
 * — total-row count: returns the {@code SELECT COUNT(*)} of the
 * underlying collection without materialising entities. Filter-aware
 * count extends this in {@code application-contract-filter}.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable}
 * — read-many: returns a bounded slice of rows. The bound is
 * intentional — the framework does not expose an unbounded
 * {@code findAll()} because doing so dies on large tables.
 * Concrete read-many shapes (paginated, filtered, projected,
 * counted) live in feature-contract modules and extend
 * {@code ListReadable}.</li>
 * </ul>
 *
 * <p>
 * Feature-contract modules ({@code application-contract-pagination},
 * {@code application-contract-filter}, future {@code -projection},
 * {@code -count}) extend the capabilities defined here rather
 * than redefining them, so a service that opts into a richer
 * read shape automatically answers the simpler ones via inherited
 * default methods.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.readable;

import org.jspecify.annotations.NullMarked;
