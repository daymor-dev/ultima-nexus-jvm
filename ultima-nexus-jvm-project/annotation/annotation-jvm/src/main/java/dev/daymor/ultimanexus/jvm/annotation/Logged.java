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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opt-in per-entity control over the framework's structured logging.
 *
 * <p>
 * The framework's {@code LoggingObservationHandler} subscribes to every
 * Micrometer observation it is wired against and emits a
 * {@code framework.entry} / {@code framework.exit} / {@code framework.error}
 * record on the canonical per-class SLF4J logger. Without
 * {@code @Logged}, the handler uses the runtime defaults
 * configured via the {@code ultima-nexus.logging.*} properties — the
 * level, whether arguments are logged, and which operations are
 * recorded. Adding {@code @Logged} to an entity overrides those
 * defaults for that entity only; every attribute set on the
 * annotation takes precedence over the matching property.
 * </p>
 *
 * <p>
 * The annotation drives the handler at <strong>runtime</strong>: the
 * framework's observation convention emits low-cardinality tags on
 * every observation opened for the entity that the handler reads and
 * acts on. No additional codegen is involved — every
 * {@code @Observed}-driven observation already carries the entity tag
 * set, and {@code @Logged} simply enriches that set with the
 * entity-level logging policy.
 * </p>
 *
 * <p>
 * Bare {@code @Logged} keeps every default — DEBUG entry / exit
 * records, no argument logging, every operation recorded:
 * </p>
 *
 * {@snippet :
 *
 * @GenerateStack
 * @Observed
 * @Logged
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * <p>
 * Production-leaning settings — INFO level, write-side arguments
 * logged, read-side operations suppressed:
 * </p>
 *
 * {@snippet :
 *
 * @GenerateStack
 * @Observed
 * @Logged(level = LogLevel.INFO, arguments = true, operations = {
 *     LoggedOperation.SAVE, LoggedOperation.UPDATE_BY_ID, LoggedOperation.DELETE_BY_ID
 * })
 * public record Order(@Nullable UUID id, String reference, BigDecimal total) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    LogLevel
 * @see    LoggedOperation
 * @see    Observed
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Logged {

    /**
     * Level at which entry / exit records are emitted for this
     * entity. Overrides the runtime
     * {@code ultima-nexus.logging.level} property when set; falls
     * through to the property (and ultimately {@link LogLevel#DEBUG})
     * when left at the default.
     *
     * @return the resolved entry / exit log level.
     */
    LogLevel level() default LogLevel.DEBUG;

    /**
     * Whether the handler should emit the operation's method
     * arguments on the entry record. Overrides the runtime
     * {@code ultima-nexus.logging.arguments} property when set.
     *
     * <p>
     * Argument values are rendered through the generated entity /
     * DTO {@code toString} — fields marked {@code @Masked} are
     * redacted before the value reaches the log record.
     * </p>
     *
     * @return whether to include method arguments on entry records.
     */
    boolean arguments() default false;

    /**
     * Whether the handler should emit a {@code framework.entry}
     * record on observation start. Overrides the runtime
     * {@code ultima-nexus.logging.entry} property when set to
     * {@code false}.
     *
     * @return whether to emit entry records.
     */
    boolean entry() default true;

    /**
     * Whether the handler should emit a {@code framework.exit}
     * record on observation stop. Overrides the runtime
     * {@code ultima-nexus.logging.exit} property when set to
     * {@code false}.
     *
     * @return whether to emit exit records.
     */
    boolean exit() default true;

    /**
     * The operations the handler should emit records for. Empty
     * (the default) records every generated operation; listing
     * operations restricts the handler to just those.
     *
     * <p>
     * Note: the handler always records {@code onError} regardless of
     * this setting — error records are the responsible baseline and
     * cannot be suppressed via the operation list.
     * </p>
     *
     * @return the operations to log, or empty for all.
     */
    LoggedOperation[] operations() default {};
}
