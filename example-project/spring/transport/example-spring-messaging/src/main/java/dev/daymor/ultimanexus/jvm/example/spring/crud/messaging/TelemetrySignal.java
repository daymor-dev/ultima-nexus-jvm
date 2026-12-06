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

package dev.daymor.ultimanexus.jvm.example.spring.crud.messaging;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * TelemetrySignal entity showcasing a message-driven transport in isolation.
 *
 * <p>
 * {@link ExposeMessaging} with {@code direction = "BOTH"} makes the
 * generator weave a Spring Cloud Stream consumer for each inbound command
 * and a store-free output adapter that relays it as a published event, in
 * place of the default REST controller and database — naming an input
 * transport replaces the REST default. The generated messaging functional
 * test drives each command through the in-memory test binder and asserts
 * it was relayed exactly once as the matching event, with nothing else in
 * the app to distract from the messaging feature.
 * </p>
 *
 * {@snippet :
 *
 * TelemetrySignal signal = new TelemetrySignal(null, "battery-low");
 * }
 *
 * @param  id   The unique identifier.
 * @param  kind The signal kind carried in the message payload.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeMessaging(destination = "telemetrySignal", direction = "BOTH")
@GenerateTests
public record TelemetrySignal(@Nullable UUID id, String kind) {

}
