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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A tenant-scoped entity with values unique within their tenant.
 *
 * <p>
 * Every tenant numbers its vouchers on its own: two tenants may both issue {@code WELCOME-10}, while one tenant
 * cannot issue it twice. The generated mapping declares both uniques per tenant, so the schema Hibernate creates
 * matches the generated migration, and the business-key lookup finds the current tenant's voucher only.
 * </p>
 *
 * {@snippet :
 *
 * Voucher voucher = new Voucher(null, "WELCOME-10", "Welcome discount");
 * }
 *
 * @param  id    The unique identifier, server-allocated on create.
 * @param  code  The code a customer types, unique within the tenant.
 * @param  label The label shown on the receipt, unique within the tenant.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@TenantScoped
public record Voucher(@Nullable UUID id, @BusinessKey String code, @Unique String label) {}
