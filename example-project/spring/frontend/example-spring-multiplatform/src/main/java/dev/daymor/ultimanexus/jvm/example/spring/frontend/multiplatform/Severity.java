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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

/**
 * How serious a ticket is.
 *
 * <p>
 * Exists to exercise the enum path of the multiplatform frontend: the
 * generator emits a Kotlin peer of this enum beside the DTOs, so the shared
 * screens can offer its constants and validate what was chosen on every
 * target the frontend compiles for.
 * </p>
 *
 * {@snippet :
 *
 * Ticket ticket = Ticket.builder().title("printer jam").severity(Severity.MAJOR).build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum Severity {

    /** Cosmetic or low-impact. */
    MINOR,

    /** Impedes work but has a workaround. */
    MAJOR,

    /** Blocks work entirely. */
    CRITICAL
}
