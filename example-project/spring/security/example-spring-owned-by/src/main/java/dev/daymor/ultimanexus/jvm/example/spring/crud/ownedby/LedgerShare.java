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

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.Transition;
import dev.daymor.ultimanexus.jvm.annotation.TransitionBy;

/**
 * An invitation to read one ledger, between two subjects, on the Jdbc store.
 *
 * <p>
 * The inviter owns the row: they create it and revoke it. The invitee is the second subject
 * ({@code alsoReadableBy}): they list and read the invitations addressed to them and accept or decline them, and
 * can do nothing else with the row. {@link Ledger} reads this entity as its grant: once the invitee accepted, they
 * read the ledger (read only); revoking or declining ends that on the next request.
 * </p>
 *
 * @param  id      The unique identifier.
 * @param  ledger  The row the invitation opens.
 * @param  inviter The subject who owns the row and sent the invitation.
 * @param  invitee The subject invited to read it.
 * @param  status  The lifecycle state, server-owned.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "inviter", sharedReadable = false, alsoReadableBy = "invitee")
@SuppressWarnings("PMD.AvoidDuplicateLiterals")
@StateMachine(field = "status", initial = "INVITED")
@Transition(from = "INVITED", on = "accept", to = "ACCEPTED", by = TransitionBy.PARTY)
@Transition(from = "INVITED", on = "decline", to = "DECLINED", by = TransitionBy.PARTY)
@Transition(from = "INVITED", on = "withdraw", to = "REVOKED", by = TransitionBy.OWNER)
@Transition(from = "ACCEPTED", on = "revoke", to = "REVOKED", by = TransitionBy.OWNER)
public record LedgerShare(
    @Nullable UUID id,

    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Ledger ledger,

    @Nullable String inviter, String invitee, ShareStatus status) {}
