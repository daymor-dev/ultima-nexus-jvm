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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.Export;
import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.LogLevel;
import dev.daymor.ultimanexus.jvm.annotation.Logged;
import dev.daymor.ultimanexus.jvm.annotation.LoggedOperation;
import dev.daymor.ultimanexus.jvm.annotation.Observed;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record representing a company.
 *
 * <p>
 * The {@link GenerateStack} annotation generates the full hexagonal
 * CRUD stack at compile time: {@code CompanyEntity},
 * {@code CompanyRepository}, {@code CompanyOutputPort},
 * {@code CompanyService}, {@code CompanyInputAdapter}, and
 * {@code CompanyController}. Custom classes extend or complement
 * the generated stack.
 * </p>
 *
 * <p>
 * The generated entity automatically infers JPA annotations:
 * {@code @Column(nullable = false)} on non-nullable fields,
 * {@code @Enumerated(EnumType.STRING)} on enum fields,
 * {@code @Version} for optimistic locking, and
 * {@code @SoftDelete} for logical deletion.
 * </p>
 *
 * {@snippet :
 *
 * Address address = new Address("123 Main St", "Springfield", "62704");
 *
 * Company company = Company.builder().name("Acme Corp").status(CompanyStatus.ACTIVE).address(address).build();
 * }
 *
 * @param  id      The unique identifier.
 * @param  name    The company name (non-nullable).
 * @param  status  The operational status.
 * @param  address The postal address (embedded value object).
 * @param  aliases The alternate trade names — a scalar
 *                 {@code @ElementCollection} that lets the customized
 *                 example exercise whole-document and list-equality
 *                 {@code op:test} preconditions the pure-annotation
 *                 path cannot host.
 * @param  labels  The company labels (ManyToMany with
 *                 intermediate entity).
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateClient(service = "company")
@Queryable(filterable = true, count = true)
@Observed
@Logged(level = LogLevel.INFO, arguments = true, operations = {
    LoggedOperation.SAVE, LoggedOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(versioned = true, auditable = true, softDelete = true))
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
@Export(formats = {
    ExportFormat.CSV, ExportFormat.EXCEL
}, fields = {
    "name", "status"
})
public record Company(
    @Nullable UUID id, String name, CompanyStatus status, @Nullable Address address, @Nullable List<String> aliases,
    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT, RelationshipFeature.EXISTS
    }) @Nullable Set<Label> labels){
}
