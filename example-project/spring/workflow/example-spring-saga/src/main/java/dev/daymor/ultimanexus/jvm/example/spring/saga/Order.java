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

package dev.daymor.ultimanexus.jvm.example.spring.saga;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * The order the saga places, persisted once the transaction commits.
 *
 * <p>
 * Its CRUD stack is generated as usual. The saga coordinates the
 * multi-service work around it — reserving stock, capturing payment,
 * scheduling shipping — which is the part no single entity's persistence
 * can express.
 * </p>
 *
 * {@snippet :
 *
 * Order order = new Order(null, "ORD-1");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The order reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Order(@Nullable UUID id, String reference) {}
