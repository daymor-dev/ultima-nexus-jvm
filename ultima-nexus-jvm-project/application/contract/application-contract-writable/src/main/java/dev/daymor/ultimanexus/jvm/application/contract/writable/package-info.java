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
 * Defines the write-side contracts for the application layer.
 *
 * <p>
 * This package contains the contracts that declare mutating
 * capabilities within the Ultima Nexus hexagonal architecture.
 * {@link dev.daymor.ultimanexus.jvm.application.contract.writable.Creatable}
 * defines the save contract,
 * {@link dev.daymor.ultimanexus.jvm.application.contract.writable.Deletable}
 * the delete-by-ID contract, and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.writable.Updatable}
 * the full-update (PUT) contract. Input ports and application
 * services implement these contracts to expose write operations to
 * the adapter layer. Partial-update (PATCH) capabilities are
 * declared by
 * {@code dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplicable}
 * in the {@code application-contract-patch} module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.writable;

import org.jspecify.annotations.NullMarked;
