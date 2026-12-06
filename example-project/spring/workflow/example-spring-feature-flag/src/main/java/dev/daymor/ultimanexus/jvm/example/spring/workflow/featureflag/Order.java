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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.featureflag;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.FeatureFlag;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * An order whose whole REST surface is gated behind the
 * {@code new-checkout} flag.
 *
 * <p>
 * With the flag on, the generated endpoints behave like any other
 * entity's. With it off, every one of them answers {@code 404} — the
 * capability is not merely refused, it is invisible, so an unreleased
 * checkout is never disclosed to a caller probing the API.
 * </p>
 *
 * @param  id        the identifier, assigned on create.
 * @param  reference the order's business reference.
 * @param  customer  the customer the order belongs to.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack
@GenerateDto
@GenerateTests
@PersistJpa
@FeatureFlag("new-checkout")
public record Order(@Nullable UUID id, String reference, String customer) {

    // The generator emits the entity, DTOs, repository, service and controller
}
