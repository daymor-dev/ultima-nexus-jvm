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

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.ApiMeta;
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * Reactively persisted, owned domain record serving the predicate-driven bulk writes.
 *
 * <p>
 * It also serves the {@link LockerSummary} projection ({@code GET /lockers/summaries} and
 * {@code GET /lockers/{id}/summary}) on the reactive store: the same owner scope applies, and the columns outside the
 * projection are never read.
 * </p>
 *
 * <p>
 * {@code @ApiMeta(idempotent = true)} makes its single writes replay-safe: a repeated {@code POST} with the same
 * {@code Idempotency-Key} and body answers the stored response, and another courier's key is never answered with
 * this courier's response ({@code LockerIdempotencyFT}).
 * </p>
 *
 * <p>
 * Its {@code relabel} action is {@code @Action(idempotent = true)}: the action endpoint replays a repeated key like
 * the single writes do ({@code LockerActionIdempotencyFT}).
 * </p>
 *
 * <p>
 * The reactive proof that a filtered write reaches only the caller's own rows: a filter that matches another
 * courier's locker finds nothing to write, and a replacement is claimed for the caller before it is stored.
 * </p>
 *
 * {@snippet :
 *
 * Locker locker = new Locker(null, "L-1", "north", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The locker label (non-nullable).
 * @param  zone  The zone the locker sits in.
 * @param  owner The courier owning the locker; decided by the framework.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@ApiMeta(idempotent = true)
@Queryable(filterable = true, projections = LockerSummary.class)
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED
})
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy("owner")
public record Locker(
    @Nullable UUID id, @NotBlank @Filter(operators = Operator.EQ) String label,
    @Filter(operators = Operator.EQ) @Nullable String zone, @Nullable String owner) {

    /**
     * Relabels the locker - an idempotent self-mutation, so a retry carrying the same {@code Idempotency-Key} is
     * answered with the stored response and never relabels again ({@code LockerActionIdempotencyFT}).
     *
     * @param  newLabel The replacement label.
     * @return          A locker carrying {@code newLabel}.
     */
    @Action(idempotent = true)
    public Locker relabel(final String newLabel) {

        return new Locker(id, newLabel, zone, owner);
    }
}
