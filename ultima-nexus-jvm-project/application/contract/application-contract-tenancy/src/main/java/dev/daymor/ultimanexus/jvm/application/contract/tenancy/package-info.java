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

/**
 * Vendor-neutral multi-tenancy contracts.
 *
 * <p>
 * Defines the framework-agnostic tenancy port surface that the
 * infrastructure layer implements and the rest of the framework reads:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext}
 * (the per-thread tenant holder),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver}
 * (extracts the tenant from a request carrier),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantResolutionSource}
 * (the narrow request view the resolver reads),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.tenancy.TokenTenant}
 * (the tenant of a request taken from the caller's validated token), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantStrategy}
 * (row-level vs. schema-per-tenant isolation).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import org.jspecify.annotations.NullMarked;
