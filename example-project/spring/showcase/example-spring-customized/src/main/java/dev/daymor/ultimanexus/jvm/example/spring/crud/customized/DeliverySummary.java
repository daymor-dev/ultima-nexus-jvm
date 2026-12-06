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
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose writes call an AI model instead of being persisted,
 * with no database at all.
 *
 * <p>
 * {@link CallAi} replaces the JPA default with an AI output adapter: the
 * generated {@code DeliverySummaryOutputPort} fulfils the service's write output
 * ports by rendering the prompt {@code "Summarize in one sentence: " + body}
 * from the entity, calling the {@code summarizer} model through the
 * vendor-neutral {@code AiCompletionPort}, and writing the completion into
 * the {@code result} field. The model name is logical: its provider and
 * options are configured at runtime, and a test supplies its own
 * {@code AiCompletionPort} stub so no real model is called.
 * </p>
 *
 * {@snippet :
 *
 * DeliverySummary deliverySummary = DeliverySummary.builder().body("a long article body").build();
 * }
 *
 * @param  id     The unique identifier, assigned by the output adapter.
 * @param  body   The text to summarize (non-nullable).
 * @param  result The model's deliverySummary, filled by the AI output adapter.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@CallAi(model = "summarizer", prompt = "Summarize in one sentence: {body}", into = "result")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record DeliverySummary(@Nullable UUID id, String body, @Nullable String result) {}
