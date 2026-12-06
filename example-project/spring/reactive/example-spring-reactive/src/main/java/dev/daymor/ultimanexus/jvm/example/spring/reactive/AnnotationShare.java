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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.Transition;
import dev.daymor.ultimanexus.jvm.annotation.TransitionBy;

/**
 * An invitation to read one courier's annotation, between two couriers.
 *
 * <p>
 * The inviter owns the row: they create it and revoke it. The invitee is the second subject
 * ({@code alsoReadableBy}): they list and read the invitations addressed to them and accept or decline them, and
 * can do nothing else with the row. {@link Annotation} reads this entity as its grant: once the invitee accepted,
 * they read the annotation (read only); revoking or declining ends that on the next request.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/annotation-shares {"annotation":{"id":"<alicesAnnotation>"},"inviter":"alice","invitee":"bob"} as alice
 * // POST /api/annotation-shares/{id}/accept as bob   -> 200, bob now reads alice's annotation
 * // POST /api/annotation-shares/{id}/revoke as alice -> 200, bob gets 404 again
 * }
 *
 * @param  id         The unique identifier.
 * @param  annotation The annotation the invitation opens.
 * @param  inviter    The courier who owns the annotation and sent the invitation.
 * @param  invitee    The courier invited to read it.
 * @param  status     The lifecycle state, server-owned.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy(value = "inviter", sharedReadable = false, alsoReadableBy = "invitee")
@StateMachine(field = "status")
@Transition(from = "INVITED", on = "accept", to = "ACCEPTED", by = TransitionBy.PARTY)
@Transition(from = "INVITED", on = "decline", to = "DECLINED", by = TransitionBy.PARTY)
@Transition(from = "INVITED", on = "withdraw", to = "REVOKED", by = TransitionBy.OWNER)
@Transition(from = "ACCEPTED", on = "revoke", to = "REVOKED", by = TransitionBy.OWNER)
public record AnnotationShare(
    @Nullable UUID id,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND)
    @Nullable Annotation annotation,

    @Nullable String inviter, String invitee, ShareStatus status) {

}
