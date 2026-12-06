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

package dev.daymor.ultimanexus.jvm.example.spring.crud.workflowgroup;

/**
 * The lifecycle status of an order, driven by the generated state machine.
 *
 * <p>
 * The {@code Order} entity's {@code status} field is a state machine over these
 * constants; the generated transition endpoints move it between them under the
 * declared guards.
 * </p>
 *
 * {@snippet :
 *
 * OrderStatus status = OrderStatus.DRAFT;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum OrderStatus {

    /** A draft order, not yet submitted. */
    DRAFT,

    /** A submitted order awaiting shipment. */
    SUBMITTED,

    /** A shipped order. */
    SHIPPED,

    /** A cancelled order. */
    CANCELLED,

    /** An archived order — a terminal, audit-only state. */
    ARCHIVED
}
