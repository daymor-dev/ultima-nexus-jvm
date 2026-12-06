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

package dev.daymor.ultimanexus.jvm.example.spring.security.privacy;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.PersonalData;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Order entity showcasing personal data reached through a relationship.
 *
 * <p>
 * An order is not the data subject, but it holds personal data about one:
 * the delivery address is the customer's home. Because the entity
 * references {@link Customer}, an access export includes its rows and an
 * erasure clears them — without the order needing to know anything about
 * privacy beyond marking which of its fields are personal.
 * </p>
 *
 * <p>
 * This is what the reference scan is for. It walks outward from the data
 * subject and finds every entity that can reach it, so adding an entity
 * that holds personal data is enough to bring it into both rights. An
 * entity that declares personal fields but reaches no subject fails the
 * build rather than being silently skipped, because data missing from an
 * erasure is data that was never erased.
 * </p>
 *
 * <p>
 * The total is deliberately not marked personal: it is commercial data the
 * business keeps after the person is anonymized, which is why an erasure
 * clears the address and leaves the row countable.
 * </p>
 *
 * {@snippet :
 *
 * Order order = new Order(null, "ORD-4471", new BigDecimal("89.90"), "12 Rue de la Paix", customer);
 * }
 *
 * @param  id              The unique identifier.
 * @param  reference       The order reference — not personal data.
 * @param  total           The order total — commercial data kept after
 *                         erasure.
 * @param  deliveryAddress The delivery address — personal data, cleared on
 *                         erasure.
 * @param  customer        The customer this order belongs to; the path the
 *                         reference scan follows to the data subject.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@PersistJpa
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Order(
    @Nullable UUID id, String reference, BigDecimal total, @PersonalData @Nullable String deliveryAddress,
    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Customer customer) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
