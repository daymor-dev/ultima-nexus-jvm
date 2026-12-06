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
 * Inbound-resilience backends applying a neutral policy at the operation
 * boundary.
 *
 * <p>
 * Exposes the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.ResilienceServiceInterceptor}
 * that runs each call to a guarded service through its gate, the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.MeteredResilienceGate}
 * decorator recording admitted / shed / timed-out outcomes through the neutral
 * metrics seam, and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.ReactiveResilienceGuard}
 * that guards a WebFlux pipeline — where, unlike the imperative path, a call
 * that outruns its budget is genuinely cancelled.
 * </p>
 *
 * <p>
 * Every type here implements or decorates the vendor-neutral
 * {@code application-contract-resilience} SPI, so an application that supplies
 * its own gate replaces these without touching a line of application code.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience;

import org.jspecify.annotations.NullMarked;
