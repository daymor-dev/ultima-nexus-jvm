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

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Coupon entity showcasing a business key on an owned entity.
 *
 * <p>
 * {@link BusinessKey} adds a second way of naming one row, {@code GET /api/coupons/by-business-key/{code}}, and
 * {@link OwnedBy} narrows it exactly as the lookup by id: the code is matched among the rows the caller may read, so
 * another subject's coupon answers {@code 404} to a caller who knows or guesses its code, as a code no coupon
 * carries does.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/coupons/by-business-key/SPRING-10 as the coupon's owner -> 200
 * // GET /api/coupons/by-business-key/SPRING-10 as any other subject -> 404
 * }
 *
 * @param  id    The unique identifier.
 * @param  code  The coupon code, unique across every coupon.
 * @param  title The coupon title (non-nullable).
 * @param  owner The subject the coupon belongs to; {@code null} means shared.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
public record Coupon(@Nullable UUID id, @BusinessKey String code, String title, @Nullable String owner)
    implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
