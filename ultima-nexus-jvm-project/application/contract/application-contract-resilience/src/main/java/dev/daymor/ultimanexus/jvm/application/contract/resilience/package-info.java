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
 * Vendor-neutral inbound-resilience contracts.
 *
 * <p>
 * Exposes the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceGate}
 * SPI the framework applies at each guarded operation boundary, the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.resilience.GuardedCallable}
 * deferred-invocation type it wraps, the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy}
 * value model an operator tunes per named policy, and the two saturation
 * signals a transport maps to a response —
 * {@link dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException}
 * for a shed call and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException}
 * for one that outran its budget. These limits bound how much work an operation
 * accepts at once, so a traffic spike or a slow dependency degrades that
 * operation instead of collapsing the service.
 * </p>
 *
 * <p>
 * The package is plain Java — no Spring, no fault-tolerance library — and ships
 * {@link dev.daymor.ultimanexus.jvm.application.contract.resilience.SemaphoreResilienceGate}
 * as a working JDK-only default, so an application can guard an operation with
 * this module alone. Framework-specific wiring lives under
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience} and the
 * reactive peer beside it; both implement this same SPI, so a different backend
 * replaces them without touching application code.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.resilience;

import org.jspecify.annotations.NullMarked;
