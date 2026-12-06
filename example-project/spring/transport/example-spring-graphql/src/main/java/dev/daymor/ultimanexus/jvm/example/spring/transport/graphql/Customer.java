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

package dev.daymor.ultimanexus.jvm.example.spring.transport.graphql;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * A customer whose orders are reachable as a batched GraphQL field.
 *
 * <p>
 * The {@code orders} field is what makes this example worth having: asking
 * a page of customers for their orders would naively cost one query per
 * customer. The generated resolver carries {@code @BatchMapping}, so the
 * whole page's orders arrive in a single query however many customers the
 * page holds.
 * </p>
 *
 * @param  id     the identifier, assigned on save.
 * @param  name   the customer's name.
 * @param  orders the customer's orders, resolved as a batched field.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@ExposeGraphQl
@Queryable(filterable = true)
@GenerateTests
public record Customer(
    @Nullable UUID id, String name,
    @Relationship(type = RelationshipType.ONE_TO_MANY, bidirectional = true, mappedBy = "customer")
    @Nullable Set<Order> orders) {}
