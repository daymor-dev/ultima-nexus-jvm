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

import java.util.UUID;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;

/**
 * The slim view of a {@link Ticket}: its id, title and severity.
 *
 * <p>
 * Served by the named-projection endpoints of the ticket and decoded by the generated multiplatform client into the
 * Kotlin peer the processor writes under this record's qualified name, so the client module needs no server type.
 * </p>
 *
 * {@snippet :
 *
 * TicketSummary summary = new TicketSummary(UUID.randomUUID(), "Printer jam", Severity.MAJOR);
 * }
 *
 * @param  id       The unique identifier.
 * @param  title    The ticket title.
 * @param  severity The ticket severity.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record TicketSummary(UUID id, String title, Severity severity) implements Projection<TicketEntity> {}
