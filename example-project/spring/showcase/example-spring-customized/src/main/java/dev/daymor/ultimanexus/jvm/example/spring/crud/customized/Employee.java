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

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Groupable;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.ValueObject;

/**
 * Employee with grouped contact information and a {@code @ManyToOne}
 * relationship to {@link Department}.
 *
 * <p>
 * The {@code email} and {@code phone} fields are grouped into an
 * embedded {@code ContactInfo} value object via repeated
 * {@link ValueObject} annotations. The resulting generated
 * {@code EmployeeEntity} contains a single {@code @Embedded
 * ContactInfoValue} field aggregating both columns, keeping the
 * domain record flat while producing a properly normalized
 * entity.
 * </p>
 *
 * <p>
 * The {@code department} field is auto-detected as a
 * {@code @ManyToOne} because {@link Department} is annotated with
 * {@link dev.daymor.ultimanexus.jvm.annotation.GenerateEntity
 * GenerateEntity}. Extra
 * {@link dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature
 * RelationshipFeature} features are requested so the generated
 * controller gets a paginated finder and an exists check.
 * </p>
 *
 * {@snippet :
 *
 * Department department = Department.builder().title("Engineering").build();
 *
 * Employee employee = Employee.builder()
 *     .firstName("Alice")
 *     .lastName("Liddell")
 *     .email("alice@acme.test")
 *     .phone("555-0100")
 *     .department(department)
 *     .build();
 * }
 *
 * @param  id         The unique identifier.
 * @param  firstName  The first name (non-nullable).
 * @param  lastName   The last name (non-nullable).
 * @param  email      The contact email (grouped into
 *                    {@code ContactInfo}).
 * @param  phone      The contact phone (grouped into
 *                    {@code ContactInfo}).
 * @param  department The owning department (auto-detected
 *                    {@code @ManyToOne}).
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(versioned = true, auditable = true, softDelete = true))
@Queryable(filterable = true, count = true, aggregate = true, hateoas = true)
@ValueObject(value = "ContactInfo", fieldAnnotations = Nullable.class)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Employee(
    @Nullable UUID id, String firstName, @Groupable String lastName, @ValueObject("ContactInfo") @Nullable String email,
    @ValueObject("ContactInfo") @Nullable String phone,
    @Relationship(generate = RelationshipFeature.FIND) @Nullable Department department) {}
