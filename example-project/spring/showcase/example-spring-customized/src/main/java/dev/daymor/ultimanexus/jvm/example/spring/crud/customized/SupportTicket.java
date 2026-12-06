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

import java.util.Locale;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.FrontendDataAccess;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.SendNotification;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Soft-deletable, restorable support supportTicket.
 *
 * <p>
 * {@code @EntityConfig(softDelete = true)} paired with
 * {@code @Persistence(restorable = true)} makes the generator map an
 * explicit {@code deleted} column ({@code @SQLDelete} +
 * {@code @SQLRestriction}) instead of Hibernate's unmapped
 * {@code @SoftDelete}, and emit the full restore surface — a
 * {@code POST /support-tickets/{id}/restore} endpoint that clears the marker so
 * a soft-deleted supportTicket becomes visible again. The entity is versioned
 * so the restore honours the same {@code If-Match} precondition the
 * delete path does.
 * </p>
 *
 * {@snippet :
 *
 * SupportTicket supportTicket = SupportTicket.builder().subject("Cannot log in").build();
 * }
 *
 * <p>
 * {@code retitle} is a <em>business action</em>: a pure method on the
 * record the framework turns into a generated {@code POST
 * /support-tickets/{id}/retitle} endpoint. The processor detects it, generates a
 * command record, a transport-neutral use case, an input adapter, and the
 * controller method — the user writes only the pure transformation, which
 * the framework wraps with load, optimistic-lock-preserving persistence,
 * and HTTP. The returned record carries the new subject; the entity's
 * {@code version} and soft-delete marker are preserved by the generated
 * bridge.
 * </p>
 *
 * {@snippet :
 *
 * SupportTicket supportTicket = SupportTicket.builder().subject("Cannot log in").build();
 *
 * SupportTicket renamed = supportTicket.retitle("Cannot log in — escalated");
 * }
 *
 * <p>
 * {@code @GenerateFrontend(dataAccess = SERVICE, backends = "vaadin")} emits a
 * Vaadin list-and-form view pair over the in-process {@code SupportTicketService}.
 * Because the supportTicket is restorable, the generated list view adds a second
 * "recently deleted" grid: it lists the soft-deleted supportTickets through the
 * generated {@code findAllDeleted} read and offers a per-row restore button that
 * clears the soft-delete marker and returns the supportTicket to the live grid — the
 * trash-and-restore control rendered without hand-written UI.
 * </p>
 *
 * <p>
 * {@code @SendNotification} adds a channel send on every persisted write.
 * It is a side effect rather than a destination, so the entity names
 * {@code @PersistJpa} explicitly: naming any output adapter replaces the
 * conventional store default, and without it the ticket would be
 * store-free and lose its read and restore surface.
 * </p>
 *
 * @param  id      The unique identifier.
 * @param  subject The supportTicket subject (non-nullable).
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(versioned = true, softDelete = true))
@Persistence(restorable = true)
@GenerateFrontend(dataAccess = FrontendDataAccess.SERVICE, backends = "vaadin")
@PersistJpa
@SendNotification(
    to = "support@example.test",
    subject = "Support ticket updated",
    body = "A support ticket was created or updated.")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record SupportTicket(@Nullable UUID id, String subject) {

    /**
     * Returns a copy of this supportTicket with a new subject — a self-mutation
     * business action exposed as {@code POST /support-tickets/{id}/retitle}.
     *
     * @param  newSubject The replacement subject.
     * @return            A supportTicket carrying {@code newSubject}.
     */
    public SupportTicket retitle(final String newSubject) {

        return new SupportTicket(id, newSubject);
    }

    /**
     * Opens a fresh supportTicket with the given subject — a static-factory
     * business action exposed as a collection-level {@code POST
     * /support-tickets/open} that responds {@code 201 Created} with a
     * {@code Location} header pointing at the new resource.
     *
     * @param  subject The subject of the new supportTicket.
     * @return         A new, unsaved supportTicket carrying {@code subject}.
     */
    public static SupportTicket open(final String subject) {

        return new SupportTicket(null, subject);
    }

    /**
     * Returns whether a subject would be escalated — a static-query
     * business action: a pure computation that loads and persists
     * nothing, exposed as a collection-level {@code POST /support-tickets/urgent}
     * returning the computed flag.
     *
     * @param  subject The subject to classify.
     * @return         {@code true} when the subject scanEvents urgency.
     */
    public static boolean urgent(final String subject) {

        return subject != null && subject.toLowerCase(Locale.ROOT).contains("urgent");
    }

    /**
     * Re-labels the subject — an asynchronous business action dispatched on
     * the framework's managed executor. The generated {@code POST
     * /support-tickets/{id}/reindex} returns {@code 202 Accepted} with a
     * {@code Location} header pointing at a pollable job-status resource.
     *
     * @return A supportTicket carrying the re-labelged subject.
     */
    @Action(async = true)
    public SupportTicket reindex() {

        return new SupportTicket(id, subject + " [reindexed]");
    }
}
