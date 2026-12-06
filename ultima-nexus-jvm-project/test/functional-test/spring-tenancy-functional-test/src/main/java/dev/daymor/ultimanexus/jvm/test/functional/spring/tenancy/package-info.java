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
 * Functional test interfaces for row-level multi-tenancy.
 *
 * <p>
 * {@link FTTenantIsolationTest} asserts that a resource created while one
 * tenant is active (through the tenant header) is listed for that tenant and
 * never for another. {@link FTTenantReadIsolationTest},
 * {@link FTTenantUpdateIsolationTest} and {@link FTTenantDeleteIsolationTest}
 * assert that another tenant reading, replacing or deleting a resource by id is
 * answered {@code 404 Not Found} while the resource stays intact for its own
 * tenant. {@link FTTenantTestBase} holds what they share: the tenant header and
 * the client acting as another tenant. The framework fills and filters each
 * {@code @TenantScoped} entity's tenant discriminator, so isolation holds with
 * no tenant predicate in the request, the response body, or any hand-written
 * code.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.tenancy;

import org.jspecify.annotations.NullMarked;
