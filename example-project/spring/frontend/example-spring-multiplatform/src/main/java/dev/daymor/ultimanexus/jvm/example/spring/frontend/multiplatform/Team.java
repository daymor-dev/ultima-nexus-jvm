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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.WebhookSubscribable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Team entity, the target a {@link Ticket}'s generated picker chooses from.
 *
 * <p>
 * It carries {@link GenerateClient} because that is what makes the choice loadable: a picker offers
 * the records that exist, so the related entity needs a client of its own for the screen to read
 * them through. An entity with no client cannot be offered, which is a limitation of the picker, not
 * of the relationship.
 * </p>
 *
 * <p>
 * Deliberately no {@code @GenerateFrontend}: a picker target does not need screens of its own. This
 * is the smaller half of the pair — what makes the example useful is that {@code Ticket} points at
 * it.
 * </p>
 *
 * <p>
 * It also exposes its change feed ({@link ExposeStream}), which makes it the example of the generated client's live
 * subscription: {@code TeamClient.changes()} is a flow of typed created, updated and deleted changes that reconnects
 * by itself, so an open picker or list follows the teams as they change.
 * </p>
 *
 * {@snippet :
 *
 * Team team = Team.builder().name("field-support").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@Events
@ExposeStream
@History(exposed = true)
@WebhookSubscribable(eventTypes = "Team.CREATED")
@GenerateClient(service = "team")
@GenerateTests
public class Team implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The team's name, which is what a picker shows for it. */
    @NotBlank
    private final String name;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Team team)) {

            return false;
        }
        return id != null && Objects.equals(id, team.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
