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
 * Transport-neutral input ports for business-action use cases.
 *
 * <p>
 * This package holds the action-side counterpart of the framework's
 * read/write input ports.
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.action.InputPortAction}
 * is the use-case base a generated per-action port extends; it supplies
 * the entity load/save seam and names no transport, so the same action
 * is driven by REST, messaging, or any other input adapter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.action;

import org.jspecify.annotations.NullMarked;
