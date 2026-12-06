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
 * Domain record representing a announcement whose domain events are
 * delivered asynchronously.
 *
 * <p>
 * {@code @Events(async = true)} scanEvents that consumers should react
 * off the request thread. The generated service publishes the same
 * {@code AnnouncementCreatedEvent} / {@code AnnouncementUpdatedEvent} /
 * {@code AnnouncementDeletedEvent} after commit; a hand-written consumer
 * ({@link AnnouncementEventRecorder}) additionally annotated
 * {@code @Async("ultimaNexusEventExecutor")} then runs on the
 * framework's dedicated event executor rather than holding the HTTP
 * thread. This is the customization the pure-annotation tier cannot
 * show.
 * </p>
 *
 * {@snippet :
 *
 * Announcement announcement = Announcement.builder().headline("Async delivery").build();
 * }
 *
 * @param  id       The unique identifier.
 * @param  headline The announcement headline (non-nullable).
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Events(async = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Announcement(@Nullable UUID id, String headline) {}
