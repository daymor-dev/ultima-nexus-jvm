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
 * A load plan referencing the {@link LoadLine} it is built from.
 *
 * <p>
 * The {@code line} field auto-detects as a {@code @ManyToOne}
 * because {@link LoadLine} is generated. {@code LoadLine} requests
 * {@link GenerateDtoMode#SINGLE}, so its generated entity lives in
 * the {@code persistence} sub-package — this pair therefore covers
 * a relationship whose target relocates its generated entity, which
 * no other showcase entity exercises.
 * </p>
 *
 * {@snippet :
 *
 * LoadPlan loadPlan = new LoadPlan(null, "LP-2026-001", null);
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The load-plan reference (non-nullable).
 * @param  line      The load line this plan is built from.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record LoadPlan(
    @Nullable UUID id, String reference, @Relationship(generate = RelationshipFeature.FIND) @Nullable LoadLine line) {}
