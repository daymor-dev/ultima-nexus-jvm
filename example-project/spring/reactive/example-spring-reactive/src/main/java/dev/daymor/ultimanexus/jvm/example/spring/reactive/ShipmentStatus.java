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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

/**
 * Lifecycle states a {@link Shipment} moves through.
 *
 * <p>
 * The legal edges are declared by the {@code @Transition}s on
 * {@link Shipment}: {@code DRAFT -> SUBMITTED -> SHIPPED}, with a type-level
 * {@code DRAFT -> CANCELLED}. The reactive guarded transition use cases refuse
 * any event illegal from the current state.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum ShipmentStatus {

    /** Initial state — a freshly created shipment. */
    DRAFT,

    /** Submitted for processing. */
    SUBMITTED,

    /** Dispatched to the carrier. */
    SHIPPED,

    /** Cancelled before submission. */
    CANCELLED
}
