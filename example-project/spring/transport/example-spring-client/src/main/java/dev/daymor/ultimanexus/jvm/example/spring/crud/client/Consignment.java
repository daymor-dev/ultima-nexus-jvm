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

package dev.daymor.ultimanexus.jvm.example.spring.crud.client;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Consignment entity showcasing the generated typed client in isolation.
 *
 * <p>
 * Alongside the full CRUD stack {@link GenerateStack} emits,
 * {@link GenerateClient} generates a {@code ConsignmentClient} — a
 * type-safe HTTP client for this entity's own REST API, taking and
 * returning the generated {@code ConsignmentEntity} boundary type. Another
 * service consumes the API without hand-writing request/response plumbing;
 * nothing else in the app distracts from the client feature.
 * </p>
 *
 * {@snippet :
 *
 * Consignment consignment = new Consignment(null, "manifest-4021");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The consignment reference.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateClient(service = "consignment")
@GenerateTests
public record Consignment(@Nullable UUID id, @Nullable String reference) {

}
