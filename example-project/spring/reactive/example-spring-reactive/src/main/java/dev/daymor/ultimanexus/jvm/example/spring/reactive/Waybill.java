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

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.Transition;

/**
 * A read-only reactive record whose only writes are its lifecycle transitions.
 *
 * <p>
 * The stack declares {@code FIND_BY_ID} and {@code FIND_ALL} only, so the generated REST surface has
 * {@code GET /waybills} and {@code GET /waybills/{id}} and no create or replace route. The state machine
 * still moves a row: the framework gives the output port the write ports a transition needs, without
 * exposing a write route. The rows are filed by the application itself, not by a client.
 * </p>
 *
 * <p>
 * {@code approve} carries a side effect, the {@link WaybillApproval} handler, which runs in the same
 * transaction as the state change: when it fails the waybill stays a draft and leaves no history row.
 * {@code reject} is {@code internal}: it has no REST route and is not advertised, so only the application
 * can reject a waybill.
 * </p>
 *
 * {@snippet :
 *
 * Waybill waybill = new Waybill(null, "WB-1", WaybillStatus.DRAFT);
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The waybill reference.
 * @param  status    The lifecycle state, driven only through transition events.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL
})
@ExposeReactiveRest
@PersistR2dbc
@StateMachine(field = "status", history = true)
@Transition(from = "DRAFT", on = "approve", to = "APPROVED", handler = "waybillApproval")
@Transition(from = "DRAFT", on = "reject", to = "REJECTED", internal = true)
public record Waybill(@Nullable UUID id, String reference, WaybillStatus status) {}
