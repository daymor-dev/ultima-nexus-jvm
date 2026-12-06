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

import dev.daymor.ultimanexus.jvm.annotation.CallAi;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record that keeps a relational store for its business rules while an
 * AI model enriches each persisted write.
 *
 * <p>
 * {@link PersistJpa} keeps the full CRUD JPA store, and {@link CallAi} adds an
 * AI enrichment that runs around the persisted write: on {@code save} and
 * {@code updateById} the entity is persisted, the prompt {@code "Summarize in
 * one sentence: " + body} is rendered, the {@code summarizer} model is called
 * through the vendor-neutral {@code AiCompletionPort}, and the completion is
 * written into {@code deliverySummary} and re-persisted — all in the same write
 * transaction. The row therefore carries both the user-supplied {@code body}
 * and the model-derived {@code deliverySummary}.
 * </p>
 *
 * {@snippet :
 *
 * RouteDigest routeDigest = RouteDigest.builder().body("a long article body").build();
 * }
 *
 * @param  id              The unique identifier, assigned by the store.
 * @param  body            The text to summarize (non-nullable).
 * @param  deliverySummary The model's deliverySummary, filled by the AI enrichment.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@CallAi(model = "summarizer", prompt = "Summarize in one sentence: {body}", into = "deliverySummary")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record RouteDigest(@Nullable UUID id, String body, @Nullable String deliverySummary) {}
