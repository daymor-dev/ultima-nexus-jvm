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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.Set;
import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A ticket whose write roles differ from those of its tasks.
 *
 * <p>
 * Anyone holding {@code USER} may write a ticket, but only {@code TASK_WRITER}
 * may write a {@link TicketTask}. {@code CREATE_WITH_CHILDREN} on {@code tasks}
 * generates {@code POST /api/tickets/with-tasks}, which creates tasks, so it
 * requires the roles of both: a caller holding only {@code USER} is refused with
 * {@code 403} and nothing is stored.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/tickets/with-tasks {"ticket":{"title":"Move"},"tasks":[{"text":"Pack"}]}
 * // -> 201 for USER + TASK_WRITER, 403 for USER alone
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The ticket text (non-nullable).
 * @param  tasks The tasks of the ticket, created together with it.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Secured(readRoles = "USER", writeRoles = "USER")
public record Ticket(
    @Nullable UUID id, String title,

    @Relationship(
        type = RelationshipType.ONE_TO_MANY,
        mappedBy = "ticket",
        generate = RelationshipFeature.CREATE_WITH_CHILDREN)
    @Nullable Set<TicketTask> tasks) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
