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
 * Vendor-neutral business-action metadata resolved from the
 * {@code @Action} annotation and method discovery.
 *
 * <p>
 * The framework's generators read the resolved
 * {@link dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog}
 * to emit each action's transport-neutral use case and its per-transport
 * adapters. The metadata lives here, independent of any specific
 * persistence backend or web framework, so every transport tier reuses
 * the same {@link dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.action;

import org.jspecify.annotations.NullMarked;
