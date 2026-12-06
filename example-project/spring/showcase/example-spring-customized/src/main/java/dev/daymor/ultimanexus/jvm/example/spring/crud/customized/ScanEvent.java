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

/**
 * Domain record for a pure message processor: driven by inbound
 * messages and emitting outbound events, with no database at all.
 *
 * <p>
 * {@link ExposeMessaging} with {@code direction = "BOTH"} makes the
 * entity message-driven on both sides. The inbound adapter calls the
 * use case from a broker message; the outbound adapter fulfils the
 * service's write output port by publishing a domain event instead of
 * persisting, with identity assigned in the adapter. The result is a
 * {@code messaging-in -> service -> messaging-out} stage that reacts and
 * forwards without a store — the JPA default is replaced, not added to.
 * </p>
 *
 * {@snippet :
 *
 * ScanEvent scanEvent = ScanEvent.builder().kind("ALERT").build();
 * }
 *
 * @param  id   The unique identifier, assigned by the output adapter.
 * @param  kind The scanEvent kind (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeMessaging(destination = "scanEvent", direction = "BOTH")
public record ScanEvent(@Nullable UUID id, String kind) {}
