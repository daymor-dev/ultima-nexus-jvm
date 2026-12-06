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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejpa;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Ledger entity showcasing explicit persistence assembly.
 *
 * <p>
 * {@link ExposeRest} and {@link PersistJpa} name the REST input adapter and the
 * JPA output adapter that a bare {@link GenerateStack} would apply by default —
 * so this entity demonstrates the explicit puzzle-assembly form produces
 * exactly the same full stack as the conventional single-annotation case.
 * </p>
 *
 * {@snippet :
 *
 * Ledger ledger = new Ledger(null, "REF-001");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The ledger reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeRest
@PersistJpa
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Ledger(@Nullable UUID id, String reference) {}
