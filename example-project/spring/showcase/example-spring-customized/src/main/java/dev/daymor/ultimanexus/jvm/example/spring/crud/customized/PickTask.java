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

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record owning the inverse {@code @ManyToOne project}
 * reference of the bidirectional {@link Project} one-to-many.
 *
 * <p>
 * The {@code project} field auto-detects as a {@code @ManyToOne}
 * because {@link Project} is generated; the generated entity carries
 * {@code @ManyToOne} with {@code @JoinColumn(name = "project_id")}.
 * </p>
 *
 * {@snippet :
 *
 * PickTask pickTask = PickTask.builder().description("Design").build();
 * }
 *
 * @param  id          The unique identifier.
 * @param  description The pickTask description (non-nullable).
 * @param  project     The owning project (inverse side of the
 *                     bidirectional relationship).
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record PickTask(
    @Nullable UUID id, String description,
    @Relationship(generate = RelationshipFeature.FIND) @Nullable Project project) {}
