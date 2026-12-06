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
 * Transport-generic input adapter for business-action endpoints.
 *
 * <p>
 * This package holds
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.action.InputAdapterAction},
 * which bridges an external boundary to an action's
 * {@link dev.daymor.ultimanexus.jvm.application.contract.action.Invocable}
 * use case through {@code Adaptable} pipelines. Its result type is
 * generic, so a REST adapter binds {@code ResponseEntity<?>} while a
 * messaging adapter binds its own reply shape, over the same use case.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.input.action;

import org.jspecify.annotations.NullMarked;
