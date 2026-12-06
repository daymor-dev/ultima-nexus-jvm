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
 * Transport-neutral contracts for business-action use cases.
 *
 * <p>
 * This package holds the action-side counterpart of the framework's
 * read/write contracts. {@link dev.daymor.ultimanexus.jvm.application.contract.action.Invocable}
 * expresses a single business action as a function from a typed command
 * to a typed result, naming no transport, so the generated use case can
 * be driven by REST, messaging, or any other input adapter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.action;

import org.jspecify.annotations.NullMarked;
