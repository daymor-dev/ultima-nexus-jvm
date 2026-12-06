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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CallHttp;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose writes are forwarded to a downstream HTTP service
 * instead of being persisted, with no database at all.
 *
 * <p>
 * {@link CallHttp} replaces the JPA default with an HTTP output adapter:
 * the generated {@code InvoiceOutputPort} fulfils the service's write
 * output ports by calling the {@code billing} service through the
 * vendor-neutral {@code HttpClientPort} — {@code save} to {@code POST
 * /invoices}, {@code updateById} to {@code PUT /invoices/{id}},
 * {@code deleteById} to {@code DELETE /invoices/{id}} — with identity
 * assigned in the adapter. The service name is logical: its base URL is
 * configured at runtime under
 * {@code ultima-nexus.http.services.billing.base-url}.
 * </p>
 *
 * {@snippet :
 *
 * Invoice invoice = Invoice.builder().amount("100.00").build();
 * }
 *
 * @param  id     The unique identifier, assigned by the output adapter.
 * @param  amount The invoice amount (non-nullable).
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@CallHttp(service = "billing", path = "/invoices")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Invoice(@Nullable UUID id, String amount) {}
