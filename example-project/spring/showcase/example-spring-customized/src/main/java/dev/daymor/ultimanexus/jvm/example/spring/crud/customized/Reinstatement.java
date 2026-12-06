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

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Soft-deletable, restorable record whose lifecycle — including the
 * restore command — is driven entirely by inbound broker messages.
 *
 * <p>
 * {@code @EntityConfig(softDelete = true)} with
 * {@code @Persistence(restorable = true)} gives the entity the same
 * restore surface a REST entity gets, and {@link ExposeMessaging} routes
 * it over messaging instead of HTTP: the generated
 * {@code ReinstatementMessageConsumers} configuration carries a
 * {@code reinstatementSave}, {@code reinstatementDelete}, and {@code reinstatementRestore}
 * consumer (among the other write operations), each driving the same use
 * case its REST peer would. A restore over messaging is a fire-and-forget
 * command — it carries only the target id and reinstates a soft-deleted
 * row unconditionally, the message-driven peer of
 * {@code POST /{id}/restore}. Persistence stays the default JPA output,
 * so the messages drive real database writes with no HTTP surface.
 * </p>
 *
 * {@snippet :
 *
 * Reinstatement reinstatement = Reinstatement.builder().label("nightly-batch").build();
 * }
 *
 * <p>
 * {@code relabel} is a <em>business action</em>: a pure self-mutation
 * method the framework turns into a generated use case. Because the entity
 * is message-driven, the action is exposed as a messaging command — a
 * generated {@code reinstatementRelabel} consumer deserializes the inbound
 * payload into the action's command record and drives the same use case a
 * REST {@code POST /{id}/relabel} endpoint would, with no controller.
 * </p>
 *
 * {@snippet :
 *
 * Reinstatement reinstatement = Reinstatement.builder().label("nightly-batch").build();
 *
 * Reinstatement relabelled = reinstatement.relabel("weekly-batch");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The reinstatement label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@ExposeMessaging(destination = "reinstatement")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Reinstatement(@Nullable UUID id, String label) {

    /**
     * Returns a copy of this reinstatement relabelled — a self-mutation
     * business action.
     *
     * @param  newLabel the new label.
     * @return          the relabelled reinstatement.
     */
    @Action
    public Reinstatement relabel(final String newLabel) {

        return new Reinstatement(id, newLabel);
    }
}
