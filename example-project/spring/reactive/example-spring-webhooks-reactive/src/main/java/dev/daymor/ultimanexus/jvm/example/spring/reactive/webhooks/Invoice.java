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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.webhooks;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.WebhookSubscribable;

/**
 * An invoice whose changes external systems can subscribe to, on the
 * reactive stack.
 *
 * <p>
 * The entity names no persistence or exposure of its own: the reactive-backend archetype's default
 * (R2DBC behind WebFlux) decides, and the webhook registry follows it.
 * </p>
 *
 * <p>
 * {@code @Events} is what there is to deliver and {@code @WebhookSubscribable}
 * is what offers it: together they give consumers a registry to register a URL
 * with, and every committed create or update is then delivered to them as a
 * signed POST through the non-blocking pipeline.
 * </p>
 *
 * {@snippet :
 *
 * Invoice invoice = new Invoice(null, "INV-1", "issued");
 * }
 *
 * @param  id        the invoice's identifier.
 * @param  reference the invoice's business reference.
 * @param  status    where the invoice stands.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Events
@WebhookSubscribable(eventTypes = {
    "Invoice.CREATED", "Invoice.UPDATED"
})
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Invoice(@Nullable UUID id, String reference, String status) {}
