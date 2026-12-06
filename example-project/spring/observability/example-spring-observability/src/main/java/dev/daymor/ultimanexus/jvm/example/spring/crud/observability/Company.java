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

package dev.daymor.ultimanexus.jvm.example.spring.crud.observability;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.LogLevel;
import dev.daymor.ultimanexus.jvm.annotation.Logged;
import dev.daymor.ultimanexus.jvm.annotation.LoggedOperation;
import dev.daymor.ultimanexus.jvm.annotation.Observed;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Company entity showcasing observability in isolation.
 *
 * <p>
 * {@link Observed} weaves Micrometer observations (metrics and traces) around
 * every generated service method, and {@link Logged} emits a structured log
 * line at {@code INFO} with arguments for the {@code SAVE} and
 * {@code DELETE_BY_ID} operations — with nothing else in the app to distract
 * from the observability feature.
 * </p>
 *
 * {@snippet :
 *
 * Company company = new Company(null, "Acme");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The company name (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@Observed
@Logged(level = LogLevel.INFO, arguments = true, operations = {
    LoggedOperation.SAVE, LoggedOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Company(@Nullable UUID id, String name) {}
