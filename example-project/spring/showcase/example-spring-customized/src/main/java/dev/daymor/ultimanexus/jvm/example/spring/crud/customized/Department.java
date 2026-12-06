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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;

/**
 * Domain record representing a department — Tier 1 customization.
 *
 * <p>
 * The {@link GenerateEntity} annotation generates
 * {@code DepartmentEntity} at compile time. The individual layer
 * interfaces ({@link DepartmentRepository},
 * {@link DepartmentOutputPort}, {@link DepartmentService},
 * {@link DepartmentInputAdapter}, {@link DepartmentController})
 * each carry their own Tier 1 annotation and extend specific
 * framework interfaces for selective operations (save, findById,
 * deleteById only).
 * </p>
 *
 * <p>
 * The {@code company} field demonstrates auto-detected JPA
 * relationships. Because {@link Company} is annotated with
 * {@link dev.daymor.ultimanexus.jvm.annotation.GenerateStack
 * GenerateStack} (an entity annotation), the annotation processor
 * automatically infers a {@code @ManyToOne} relationship on the
 * generated {@code DepartmentEntity}. No explicit
 * {@link dev.daymor.ultimanexus.jvm.annotation.Relationship
 * Relationship} annotation is required.
 * </p>
 *
 * {@snippet :
 *
 * Company company = Company.builder().name("Acme Corp").status(CompanyStatus.ACTIVE).build();
 *
 * Department department = Department.builder().title("Engineering").company(company).build();
 * }
 *
 * @param  id      The unique identifier.
 * @param  title   The department title.
 * @param  company The owning company (auto-detected as
 *                 {@code @ManyToOne}).
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateEntity
public record Department(@Nullable UUID id, @Nullable String title, @Nullable Company company) {}
