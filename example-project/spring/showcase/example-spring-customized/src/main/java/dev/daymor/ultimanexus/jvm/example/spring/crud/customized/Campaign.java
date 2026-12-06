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

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.groups.Default;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Marketing campaign record showcasing request-body validation groups, the
 * showcase for {@code @GenerateDto(validationGroups = ..., createGroups = ...,
 * replaceGroups = ...)}.
 *
 * <p>
 * The campaign's constraints belong to five groups. The name's
 * {@code @NotBlank} is ungrouped, so it belongs to {@link Default}; the
 * budget's {@code @PositiveOrZero} belongs to {@link DraftChecks}; the landing
 * page's {@code @NotBlank} belongs to {@link LaunchChecks}. Listing
 * {@code Default} and {@code DraftChecks} in {@code validationGroups} makes the
 * generated create ({@code POST}) and replace ({@code PUT /{id}}) endpoints
 * both validate the body against those two groups: a blank name or a negative
 * budget answers {@code 400}, while a campaign without a landing page is
 * accepted, because the launch rules are not a drafting concern.
 * </p>
 *
 * <p>
 * The two remaining groups apply to one operation each. The budget's
 * {@code @Positive} belongs to {@link NewCampaignChecks}, listed in
 * {@code createGroups}: a new campaign must start funded, while an edit may
 * pause it at zero. The revision note's {@code @NotBlank} belongs to
 * {@link RevisionChecks}, listed in {@code replaceGroups}: a replacement must
 * say why the campaign changed, while a new campaign has nothing to explain.
 * </p>
 *
 * {@snippet :
 *
 * Campaign campaign = new Campaign(null, "Spring sale", 2500.0, null, null);
 * }
 *
 * @param  id           The unique identifier.
 * @param  name         The campaign name, required in every group listed.
 * @param  budget       The campaign budget, never negative once saved and
 *                      above zero when created.
 * @param  landingPage  The page visitors land on, required only to launch.
 * @param  revisionNote Why the campaign last changed, required on every
 *                      replacement.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
@GenerateStack
@GenerateDto(validationGroups = {
    Default.class, DraftChecks.class
}, createGroups = NewCampaignChecks.class, replaceGroups = RevisionChecks.class)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Campaign(
    @Nullable UUID id, @NotBlank String name,
    @PositiveOrZero(groups = DraftChecks.class) @Positive(groups = NewCampaignChecks.class) Double budget,
    @Nullable @NotBlank(groups = LaunchChecks.class) String landingPage,
    @Nullable @NotBlank(groups = RevisionChecks.class) String revisionNote) {}
