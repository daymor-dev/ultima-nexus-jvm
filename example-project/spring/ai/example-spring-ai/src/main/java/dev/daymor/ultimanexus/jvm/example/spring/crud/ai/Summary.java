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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ai;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CallAi;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Summary entity showcasing AI model enrichment in isolation.
 *
 * <p>
 * {@link CallAi} weaves an output adapter that sends the {@code body} to the
 * {@code summarizer} model through the vendor-neutral {@code AiCompletionPort}
 * and stores its completion in {@code result} on each write — here backed by a
 * deterministic stub so the showcase runs offline, with nothing else in the app
 * to distract from the AI feature.
 * </p>
 *
 * {@snippet :
 *
 * Summary summary = new Summary(null, "A long article body to condense.", null);
 * }
 *
 * @param  id     The unique identifier.
 * @param  body   The source text to summarize (non-nullable).
 * @param  result The model-generated summary, populated on write.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@CallAi(model = "summarizer", prompt = "Summarize in one sentence: {body}", into = "result")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Summary(@Nullable UUID id, String body, @Nullable String result) {}
