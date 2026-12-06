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
 * Customized REST API example demonstrating two approaches to
 * extend the generated CRUD stack with custom business logic.
 *
 * <p>
 * <strong>Approach 1 — {@code @GenerateStack} + custom extensions
 * (Company):</strong>
 * Uses {@code @GenerateStack} on a record to generate the full
 * hexagonal stack (all 6 operations), then extends it with
 * hand-written classes for custom search functionality.
 * </p>
 * <ul>
 * <li>{@link Company} -- {@code @GenerateStack} CRUD generation</li>
 * <li>{@link CompanySearchRepository} -- extends generated repo
 * with custom Spring Data query</li>
 * <li>{@link CompanySearchService} -- custom search logic</li>
 * <li>{@link CompanySearchController} -- custom search
 * endpoint</li>
 * </ul>
 *
 * <p>
 * <strong>Approach 2 — Tier 1 interfaces extending framework types
 * (Department):</strong>
 * Uses individual {@code @GenerateRepository},
 * {@code @GenerateOutputPort}, {@code @GenerateService},
 * {@code @GenerateInputAdapter}, and
 * {@code @GenerateController} on custom interfaces that each
 * extend the specific framework interfaces for selective
 * operations (save, findById, existsById, deleteById only).
 * The {@link DepartmentController} adds a custom search
 * endpoint via default method with an auto-injected
 * repository dependency.
 * </p>
 * <ul>
 * <li>{@link Department} -- {@code @GenerateEntity} entity</li>
 * <li>{@link DepartmentRepository} -- Tier 1 repository +
 * custom {@code findByTitle} query</li>
 * <li>{@link DepartmentOutputPort} -- Tier 1 output port</li>
 * <li>{@link DepartmentService} -- Tier 1 service</li>
 * <li>{@link DepartmentInputAdapter} -- Tier 1 input adapter</li>
 * <li>{@link DepartmentController} -- Tier 1 controller +
 * custom search endpoint</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import org.jspecify.annotations.NullMarked;
