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

package dev.daymor.ultimanexus.jvm.example.spring.transport.grpc;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * A shipment uploaded in batches over gRPC.
 *
 * <p>
 * Pairing {@code @Bulk} with {@code @ExposeGrpc} publishes a
 * <em>client-streaming</em> procedure alongside the unary ones: the
 * caller pushes one message per row as it produces them rather than
 * building a single enormous request, and the server answers once with
 * the batch outcome when the caller half-closes.
 * </p>
 *
 * <p>
 * The rows are still applied in one call, so the batch keeps the single
 * safety policy, transaction, and idempotency key that distinguish a
 * bulk write from a loop of single writes.
 * </p>
 *
 * {@snippet :
 *
 * Shipment shipment = Shipment.builder().tracking("SHP-1").build();
 * }
 *
 * @param  id       the identifier, assigned on save.
 * @param  tracking the carrier's tracking code.
 * @author          Malcolm Rozé
 * @see             Order
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@ExposeGrpc
@Bulk(operations = BulkOperation.SAVE_ALL, filterRequiredPolicy = BulkSafety.OFF)
@GenerateTests
public record Shipment(@Nullable UUID id, String tracking) {}
