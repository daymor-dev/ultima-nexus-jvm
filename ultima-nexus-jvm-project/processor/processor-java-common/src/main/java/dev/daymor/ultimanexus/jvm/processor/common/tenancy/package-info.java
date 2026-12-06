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
 * Vendor-neutral multi-tenancy metadata resolved from the
 * {@code @TenantScoped} annotation.
 *
 * <p>
 * The persistence backend's entity generator reads the resolved
 * {@link dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope}
 * and — when row-level tenancy is requested — emits the backend's
 * tenant-discriminator field (Hibernate's {@code @TenantId}). The
 * metadata lives here, independent of any specific persistence backend,
 * so each backend decides how to realise the capability.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.tenancy;

import org.jspecify.annotations.NullMarked;
