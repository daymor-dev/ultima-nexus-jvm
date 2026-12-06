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
 * Example Spring Boot REST API application demonstrating the
 * Ultima Nexus JVM hexagonal architecture.
 *
 * <p>
 * This package contains a complete CRUD application for a
 * {@code Company} resource, organized in layers following the
 * hexagonal (ports and adapters) pattern.
 * {@link CompanyEntity} serves as both the inbound API model and
 * the JPA persistent entity, removing the need for a separate DTO.
 * </p>
 * <ul>
 * <li>{@link CompanyEntity} -- JPA entity and API model</li>
 * <li>{@link CompanyController} -- REST controller (input)</li>
 * <li>{@link CompanyInputAdapter} -- input adapter</li>
 * <li>{@link CompanyService} -- service layer</li>
 * <li>{@link CompanyOutputPort} -- output port</li>
 * <li>{@link CompanyRepository} -- Spring Data repository</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import org.jspecify.annotations.NullMarked;
