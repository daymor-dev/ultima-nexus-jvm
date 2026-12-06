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
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * An invoice whose procedures are guarded by role over gRPC.
 *
 * <p>
 * {@code @Secured} holds over gRPC exactly as it does over REST: clerks and
 * auditors may read invoices, only clerks may issue, change or cancel one.
 * A call without a valid bearer token is answered {@code UNAUTHENTICATED}
 * and a caller holding the wrong role {@code PERMISSION_DENIED}, before the
 * request message is read.
 * </p>
 *
 * {@snippet :
 *
 * InvoiceServiceGrpc.InvoiceServiceBlockingStub clerk = InvoiceServiceGrpc.newBlockingStub(channel)
 *     .withInterceptors(new BearerTokenAuthenticationInterceptor(clerkToken));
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
@ExposeGrpc
@Secured(readRoles = {
    "CLERK", "AUDITOR"
}, writeRoles = "CLERK")
@GenerateTests
public record Invoice(@Nullable UUID id, String number) {}
