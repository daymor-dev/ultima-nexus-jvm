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
 * Vendor-neutral contracts for orchestrated sagas — multi-step business
 * transactions that span services and undo themselves by compensation
 * rather than by rollback.
 *
 * <p>
 * A distributed transaction has no rollback: once a step has charged a
 * card or reserved stock in another service, the only way back is a
 * business action that reverses it. This package models that as an
 * ordered list of {@link
 * dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStep} pairs —
 * a forward action and the compensation that undoes it — driven by a
 * {@link
 * dev.daymor.ultimanexus.jvm.application.contract.saga.SagaCoordinatorPort}
 * that runs them in order and, on failure, compensates the committed
 * ones in reverse.
 * </p>
 *
 * <p>
 * Every type here depends on the JDK alone. The coordinator is
 * orchestrated rather than choreographed because a central driver keeps
 * the whole transaction inspectable in one place, and the durable
 * {@link
 * dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort}
 * record is what lets an interrupted saga finish rather than stall
 * half-applied.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.saga;

import org.jspecify.annotations.NullMarked;
