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

import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record showcasing the generated typed client.
 *
 * <p>
 * Alongside the full CRUD stack {@link GenerateStack} emits, the
 * {@link GenerateClient} annotation generates a {@code StatementClient} — a
 * type-safe HTTP client for this entity's own REST API, taking and returning the
 * generated {@code StatementEntity} boundary type. The client depends only on
 * the vendor-neutral {@code ClientTransport}, so the same generated client runs
 * against the Spring {@code RestClient} transport in this application and the JDK
 * {@code HttpClient} transport in a standalone consumer.
 * </p>
 *
 * {@snippet :
 *
 * // The generated client calls the "statement" service at its configured base URL
 * StatementClient client = new StatementClient(transport);
 *
 * StatementEntity created = client.save(StatementEntity.builder().title("Q1").build());
 *
 * StatementEntity fetched = client.findById(created.getId());
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The statement title.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateClient(service = "statement")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Statement(@Nullable UUID id, @Nullable String title) {}
