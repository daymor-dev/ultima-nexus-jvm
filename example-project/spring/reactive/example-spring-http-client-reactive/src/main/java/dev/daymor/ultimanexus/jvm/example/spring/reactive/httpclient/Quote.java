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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.httpclient;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CallHttpReactive;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Quote entity whose writes are sent to a downstream pricing service
 * reactively instead of persisted.
 *
 * <p>
 * {@link ExposeReactiveRest} serves the writes from a WebFlux controller, and
 * {@link CallHttpReactive} makes the generated reactive output adapter send
 * each one to the {@code pricing} service's {@code /quotes} endpoint through
 * the reactive HTTP client, so no request thread ever waits on the service. A
 * write the service refuses fails the request rather than reporting the quote
 * as created.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/quotes {"reference":"Q-1","currency":"EUR"} → 201, sent to pricing POST /quotes
 * // POST /api/quotes {"reference":"REJECT","currency":"EUR"} → 502, the pricing service answered 503
 * }
 *
 * @param  id        The unique identifier, assigned when the quote is sent.
 * @param  reference The quote reference (non-nullable).
 * @param  currency  The currency the quote is priced in (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@CallHttpReactive(service = "pricing", path = "/quotes")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Quote(@Nullable UUID id, String reference, String currency) {}
