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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * Voucher entity showcasing an internal save on the Spring Data JDBC backend.
 *
 * <p>
 * A voucher is only ever created by {@link VoucherIssueController}, which decides who may issue one. The stack keeps
 * the generated service, input port, output port and store adapter save through {@link CrudOperation#SAVE_INTERNAL},
 * and no transport exposes it: {@code POST /api/vouchers} does not exist, while reads and deletes stay generated.
 * Its generated functional suite cannot create a voucher over HTTP either, so it writes the rows it reads straight
 * into the {@code voucher} table through the {@code JdbcAggregateTemplate}, and names no JPA type.
 * </p>
 *
 * {@snippet :
 *
 * Voucher voucher = new Voucher(null, "SPRING-26");
 * }
 *
 * @param  id   The unique identifier.
 * @param  code The voucher code.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.SAVE_INTERNAL, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID
})
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Voucher(@Nullable UUID id, String code) {

}
