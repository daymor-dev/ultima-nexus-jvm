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
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.WebhookSubscribable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * An entity whose name has two words, offering webhooks without naming a path.
 *
 * <p>
 * The registry is served under the entity's own kebab-case plural path,
 * {@code /track-processings}, which is what leaving {@code path} empty means.
 * </p>
 *
 * {@snippet :
 *
 * TrackProcessing processing = new TrackProcessing(null, "TP-1");
 * }
 *
 * @param  id        the processing's identifier.
 * @param  reference the processing's business reference.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@PersistJpa
@Events
@WebhookSubscribable(eventTypes = "TrackProcessing.CREATED")
public record TrackProcessing(@Nullable UUID id, String reference) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
