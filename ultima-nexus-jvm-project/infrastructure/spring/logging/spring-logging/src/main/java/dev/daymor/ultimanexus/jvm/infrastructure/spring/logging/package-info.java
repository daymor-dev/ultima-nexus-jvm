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
 * SLF4J / MDC bridge for the vendor-neutral logging contracts in
 * {@code dev.daymor.ultimanexus.jvm.application.contract.logging}.
 *
 * <p>
 * The {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.LoggingObservationHandler}
 * subscribes to every Micrometer observation the framework or Spring
 * Boot opens and emits a structured SLF4J entry / exit / error record
 * on the canonical per-class logger via SLF4J 2.x's fluent
 * {@code addKeyValue} API, so JSON encoders (Spring Boot 3.4+
 * built-in {@code logging.structured.format.console=ecs} / Logstash /
 * GELF starter formats) capture each observation's tags as first-class
 * structured fields.
 * </p>
 *
 * <p>
 * The {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcLoggingContext}
 * binds correlation keys to SLF4J's MDC, and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcCorrelationIdFilter}
 * populates the canonical request-id binding from an inbound
 * {@code X-Request-ID} / {@code traceparent} header (or a freshly
 * generated UUID) on every request.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.logging;

import org.jspecify.annotations.NullMarked;
