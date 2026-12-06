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

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * Reactively persisted domain record serving every predicate-driven bulk write.
 *
 * <p>
 * The reactive proof of {@code UPDATE_FILTERED}, {@code PATCH_FILTERED}, {@code DELETE_FILTERED} and
 * {@code DELETE_ALL}: one request replaces, patches or deletes every crate the typed filter matches, with the
 * same routes, affected-row cap, {@code ?limit} and {@code ?dryRun} bounds and {@code 422} refusal of an
 * unfiltered write as the blocking stack. Each matched crate is written through the single-row write, so the
 * history trail and the events see every one.
 * </p>
 *
 * {@snippet :
 *
 * Crate crate = new Crate(null, "C-1", "north", 3);
 * }
 *
 * @param  id     The unique identifier.
 * @param  label  The crate label (non-nullable).
 * @param  zone   The warehouse zone the crate sits in.
 * @param  weight The weight in kilograms.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED,
    BulkOperation.DELETE_ALL
}, maxAffectedRows = Crate.MAX_AFFECTED_ROWS)
@Events
@History
public record Crate(@Nullable UUID id, @NotBlank @Filter(operators = {
    Operator.EQ, Operator.STARTS_WITH
    }) String label, @Filter(operators = Operator.EQ) @Nullable String zone, @Nullable Integer weight){

    /** The most crates one filtered write may touch. */
    static final int MAX_AFFECTED_ROWS = 4;
}
