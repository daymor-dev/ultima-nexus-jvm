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

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record representing an article that publishes domain events.
 *
 * <p>
 * The {@link Events} annotation makes the generated service publish a
 * {@code ArticleCreatedEvent} / {@code ArticleUpdatedEvent} /
 * {@code ArticleDeletedEvent} after each write commits. A hand-written
 * {@code @TransactionalEventListener} consumer
 * ({@link ArticleEventRecorder}) listens for them — the customization
 * the pure-annotation tier cannot show.
 * </p>
 *
 * {@snippet :
 *
 * Article article = Article.builder().title("Hexagonal events").build();
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The article title (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Events
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Article(@Nullable UUID id, String title) {}
