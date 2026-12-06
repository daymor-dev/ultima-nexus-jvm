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

import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose writes are driven by inbound broker messages, with no
 * REST surface.
 *
 * <p>
 * Naming {@link ExposeMessaging} makes the entity message-driven
 * instead of REST-driven: the REST controller default is replaced by a
 * generated {@code DispatchMessageConsumers} configuration with one
 * {@code Consumer} bean per write operation, each rebuilding the model
 * from an inbound message and calling the same use case a controller
 * would. Persistence stays the default JPA output, so a broker message
 * drives a real database write with no HTTP surface at all.
 * </p>
 *
 * {@snippet :
 *
 * Dispatch dispatch = Dispatch.builder().reference("D-001").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The dispatch reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeMessaging(destination = "dispatch")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Dispatch(@Nullable UUID id, String reference) {}
