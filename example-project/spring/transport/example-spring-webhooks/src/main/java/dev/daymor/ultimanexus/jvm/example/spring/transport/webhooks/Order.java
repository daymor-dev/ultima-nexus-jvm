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

package dev.daymor.ultimanexus.jvm.example.spring.transport.webhooks;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.WebhookSubscribable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * An order whose changes external systems can subscribe to.
 *
 * <p>
 * {@code @Events} is what there is to deliver and {@code @WebhookSubscribable}
 * is what offers it: together they give consumers a registry to register a URL
 * with, and every create or update is then delivered to them as a signed POST.
 * </p>
 *
 * {@snippet :
 *
 * Order order = new Order(null, "ORD-1", "shipped");
 * }
 *
 * @param  id        the order's identifier.
 * @param  reference the order's business reference.
 * @param  status    where the order stands.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@PersistJpa
@Queryable(filterable = true)
@Events
@WebhookSubscribable(eventTypes = {
    "Order.CREATED", "Order.UPDATED"
})
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Order(@Nullable UUID id, String reference, String status) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
