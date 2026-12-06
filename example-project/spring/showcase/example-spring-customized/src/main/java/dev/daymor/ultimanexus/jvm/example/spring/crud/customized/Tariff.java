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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BatchJob;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Tariff showcasing a custom batch job whose reader and writer the application
 * supplies.
 *
 * <p>
 * {@code @BatchJob} generates the chunk step, the {@code TariffRefresh} job and
 * the {@code POST /tariffs/batch/tariffrefresh} trigger that launches it off the
 * request thread; the step reads through the {@code tariffRefreshReader} bean
 * and writes through the {@code tariffRefreshWriter} bean that
 * {@link TariffRefreshBatchConfig} declares. Any source or sink the framework
 * does not special-case plugs in this way — here a fixed rate card saved
 * through the generated save use case.
 * </p>
 *
 * {@snippet :
 *
 * // POST /tariffs/batch/tariffrefresh → 202 Accepted with a job-status Location
 * }
 *
 * @param  id       The unique identifier.
 * @param  lane     The shipping lane the rate applies to (non-nullable).
 * @param  currency The currency the rate is quoted in (non-nullable).
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@BatchJob(name = "TariffRefresh", reader = "tariffRefreshReader", writer = "tariffRefreshWriter")
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Tariff(@Nullable UUID id, @NotBlank String lane, @NotBlank String currency) {}
