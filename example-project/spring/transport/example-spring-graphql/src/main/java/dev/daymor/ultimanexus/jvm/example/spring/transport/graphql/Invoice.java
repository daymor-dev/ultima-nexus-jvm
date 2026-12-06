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

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * An invoice whose GraphQL fields are guarded by role.
 *
 * <p>
 * {@code @Secured} holds over GraphQL exactly as it does over REST and
 * gRPC: clerks and auditors may query invoices, only clerks may create,
 * update or delete one. Every field is checked where it is resolved, so a
 * caller holding none of a field's roles gets a {@code FORBIDDEN} error and
 * no data for that field, while a request without a valid bearer token is
 * refused by the application's security chain before it reaches the
 * GraphQL engine.
 * </p>
 *
 * {@snippet :
 * mutation { createInvoice(input: { number: "INV-1" }) { id } }  # needs CLERK
 * query { invoices(first: 10) { edges { node { number } } } }  # needs CLERK or AUDITOR
 * }
 *
 * @param  id     the identifier, assigned on save.
 * @param  number the invoice number.
 * @author        Malcolm Rozé
 * @see           Order
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@ExposeGraphQl
@Secured(readRoles = {
    "CLERK", "AUDITOR"
}, writeRoles = "CLERK")
@GenerateTests
public record Invoice(@Nullable UUID id, String number) {}
