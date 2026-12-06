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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The level at which the framework's logging observation handler
 * emits its {@code framework.entry} / {@code framework.exit} records.
 *
 * <p>
 * Drives both the {@link Logged#level()} annotation attribute and the
 * {@code ultima-nexus.logging.level} runtime property. The handler
 * never escalates above {@link #WARN} for routine entry / exit records
 * — error records are always emitted at {@code ERROR}, regardless of
 * this value, when an observation fails.
 * </p>
 *
 * {@snippet :
 *
 * @GenerateStack
 * @Logged(level = LogLevel.INFO)
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Logged
 * @since  0.9.0
 */
public enum LogLevel {

    /** Trace level — finest granularity; almost never enabled in production. */
    TRACE,

    /** Debug level — the framework default for routine entry / exit records. */
    DEBUG,

    /** Info level — appropriate when CRUD operations are part of the audit trail. */
    INFO,

    /** Warn level — for entries an operator must notice in production logs. */
    WARN
}
