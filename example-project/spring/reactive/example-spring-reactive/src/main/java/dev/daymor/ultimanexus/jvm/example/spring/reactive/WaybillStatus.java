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
 * Lifecycle states a {@link Waybill} moves through.
 *
 * <p>
 * {@code DRAFT -> APPROVED} and {@code DRAFT -> REJECTED}, both declared by the
 * type-level {@code @Transition}s on {@link Waybill}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum WaybillStatus {

    /** Initial state: filed, not yet decided. */
    DRAFT,

    /** Approved by a reviewer. */
    APPROVED,

    /** Rejected by a reviewer. */
    REJECTED
}
