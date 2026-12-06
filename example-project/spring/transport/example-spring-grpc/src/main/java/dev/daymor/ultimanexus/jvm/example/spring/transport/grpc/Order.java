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

import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;

/**
 * An order reachable over gRPC.
 *
 * <p>
 * {@code @ExposeGrpc} replaces the conventional REST surface with a gRPC
 * one: the generator emits {@code Order.proto} describing the messages
 * and the {@code OrderService} procedures, plus the service
 * implementation that drives the same use-case core the REST controller
 * would have driven.
 * </p>
 *
 * <p>
 * The link to {@link Customer} shows how an association crosses a
 * protobuf boundary — as the related row's identifier, since a protobuf
 * message has no lazy reference.
 * </p>
 *
 * {@snippet :
 *
 * Order order = Order.builder().reference("ORD-1").build();
 * }
 *
 * @param  id        the identifier, assigned on save.
 * @param  reference the caller-facing order reference.
 * @param  quantity  how many units the order is for.
 * @param  customer  the customer the order belongs to.
 * @author           Malcolm Rozé
 * @see              Customer
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@ExposeGrpc
@Queryable(filterable = true)
@GenerateTests
public record Order(
    @Nullable UUID id, String reference, @Nullable Integer quantity, @Relationship @Nullable Customer customer) {}
