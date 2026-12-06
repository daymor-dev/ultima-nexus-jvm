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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.RateLimit;

/**
 * Reactively persisted domain record whose endpoints are rate limited.
 *
 * <p>
 * The reactive proof of {@link RateLimit}: the generated WebFlux controller
 * carries the policy, and the reactive rate-limit starter enforces it with the
 * same {@code 429}, {@code Retry-After}, {@code RateLimit-*} headers and
 * problem body as the servlet stack. The small {@code probe} tier lets the
 * generated functional test exhaust a bucket in a few requests while ordinary
 * traffic keeps the generous base limit; keying by API key keeps that
 * deliberately exhausted bucket apart from every other caller's.
 * </p>
 *
 * {@snippet :
 *
 * Beacon beacon = new Beacon(null, "north-gate");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The beacon label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.FIND_ALL, CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID
})
@ExposeReactiveRest
@PersistR2dbc
@RateLimit(value = "1000/minute", keyBy = "API_KEY", tier = "probe=5/minute")
@GenerateTests
public record Beacon(@Nullable UUID id, String label) {}
