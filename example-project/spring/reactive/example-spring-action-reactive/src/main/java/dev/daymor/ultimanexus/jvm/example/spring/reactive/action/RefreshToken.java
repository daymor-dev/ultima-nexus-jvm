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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Expires;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Indexed;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * A refresh token of a sign-in, deleted when it expires and a few minutes after it was rotated.
 *
 * <p>
 * {@code @Expires} deletes a token once its {@code expiresAt} has passed. {@code spent = "consumedAt"} adds the
 * early rule: a token rotated long before it expires is dead weight in the table every refresh looks a hash up in,
 * so the same scheduled purge also deletes the rows whose {@code consumedAt} is set, once {@code spentAfter} has
 * passed. The wait is the window in which a replayed, already-rotated token can still be recognised as spent. A
 * token that is neither expired nor consumed is never deleted.
 * </p>
 *
 * {@snippet :
 *
 * RefreshToken token = new RefreshToken(null, "9f2c", Instant.now(), null, session);
 * }
 *
 * @param  id         The token's identifier, assigned on insert.
 * @param  hash       The hash of the token.
 * @param  expiresAt  When the token stops being valid; indexed because the purge ranges over it.
 * @param  consumedAt When the token was rotated, or {@code null} while it is live; indexed because the purge ranges
 *                    over it.
 * @param  session    The sign-in the token belongs to.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@PersistR2dbc
@Expires(field = "expiresAt", spent = "consumedAt", spentAfter = "PT5M", name = "refresh-token-expiry")
public record RefreshToken(
    @Nullable UUID id, String hash, @Indexed Instant expiresAt, @Indexed @Nullable Instant consumedAt,
    @Relationship(type = RelationshipType.MANY_TO_ONE) SignInSession session) {}
