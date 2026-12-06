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

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.Check;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;

/**
 * Reactively persisted domain record keeping a queryable audit trail.
 *
 * <p>
 * The reactive proof of {@link History}: every committed create, update, and
 * delete over the WebFlux stack appends one revision to the shared trail,
 * exposed at {@code GET /vouchers/{id}/history}. Because a reactive write
 * commits on a {@code ReactiveTransactionManager} rather than a thread-bound
 * one, {@link Events} publishing carries the reactive transaction context so
 * the recording bridge observes the commit — without it a reactive audit
 * trail would silently record nothing.
 * </p>
 *
 * <p>
 * The balance may not go negative, and only the table's {@code CHECK} says so:
 * a negative balance passes the request's validation and is refused by the
 * store over R2DBC, which the framework answers {@code 400}.
 * </p>
 *
 * {@snippet :
 *
 * Voucher voucher = new Voucher(null, "VCH-1", new BigDecimal("10.00"));
 * }
 *
 * @param  id      The unique identifier.
 * @param  code    The voucher code (non-nullable).
 * @param  balance The voucher balance.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL, BulkOperation.DELETE_ALL_BY_ID
})
@Events
@History
@GenerateTests
public record Voucher(
    @Nullable UUID id, @NotBlank String code,
    @Check(name = "chk_voucher_balance", expression = "balance >= 0") BigDecimal balance) {}
