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
 * Functional test interfaces for the business-action surface.
 *
 * <p>
 * Provides {@link dev.daymor.ultimanexus.jvm.test.functional.spring.action.FTActionTest}
 * — a single mixin whose default tests drive every generated action
 * endpoint through the full HTTP stack and assert its shape-specific
 * contract: a self-mutation answers {@code 200} with the mutated
 * resource, a void action {@code 204}, a query the computed value, a
 * static factory {@code 201 Created} with a {@code Location}, a static
 * query the computed value, and a bulk mutation the affected-row count.
 * Each invocation is described to the mixin by an
 * {@link dev.daymor.ultimanexus.jvm.test.functional.spring.action.ActionInvocation}
 * the generator supplies.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.action;

import org.jspecify.annotations.NullMarked;
