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

package dev.daymor.ultimanexus.jvm.application.contract.logging;

/**
 * Canonical keys the framework's observation convention writes onto
 * the {@code Observation.Context} bag and the framework's logging
 * observation handler reads back.
 *
 * <p>
 * The Micrometer Observation API defines {@code Observation.Context}
 * as a {@code Map}-like container shared between the producer side
 * (convention / aspect) and the consumer side (handler). The
 * framework uses these well-known string keys to pass per-observation
 * data the canonical Micrometer API does not expose — the target
 * class for per-class SLF4J logger resolution, and the deferred
 * argument-rendering supplier the handler invokes only when
 * argument-logging is enabled for the observation.
 * </p>
 *
 * <p>
 * Both keys are vendor-neutral string constants intentionally — the
 * SPI module pulls no Spring / Micrometer dependency, so a future
 * Quarkus / Micronaut observation backend can use the same convention
 * → handler hand-off shape.
 * </p>
 *
 * {@snippet :
 *
 * // Producer (observation convention or aspect):
 * context.put(ObservationLoggingKeys.TARGET_CLASS, joinPoint.getTarget().getClass());
 * context.put(ObservationLoggingKeys.ARGUMENTS_SUPPLIER,
 *     (java.util.function.Supplier<String>) () -> arguments(joinPoint));
 *
 * // Consumer (logging handler):
 * Class<?> target = context.get(ObservationLoggingKeys.TARGET_CLASS);
 * Supplier<String> args = context.get(ObservationLoggingKeys.ARGUMENTS_SUPPLIER);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class ObservationLoggingKeys {

    /**
     * Key under which the convention stashes the intercepted target's
     * concrete class so the logging handler can resolve a per-class
     * SLF4J logger without reflection. Value type: {@link Class}.
     */
    public static final String TARGET_CLASS = "ultima-nexus.logging.target-class";

    /**
     * Key under which the convention stashes a deferred
     * {@link java.util.function.Supplier} of the rendered
     * argument-list string. Deferred so the rendering cost (which
     * invokes the entity / DTO {@code toString} for every argument) is
     * paid only when the logging handler decides — based on the
     * observation's logged.arguments tag and the runtime property
     * fallback — that arguments should appear on the record. Value
     * type: {@link java.util.function.Supplier Supplier&lt;String&gt;}.
     */
    public static final String ARGUMENTS_SUPPLIER = "ultima-nexus.logging.arguments-supplier";

    /**
     * Low-cardinality observation tag key carrying the resolved log
     * level the framework's logging observation handler should emit
     * entry / exit records at for this observation. Set by the
     * framework's observation convention when the entity carries
     * {@code @Logged(level = ...)}; falls through to the runtime
     * {@code ultima-nexus.logging.level} property when absent.
     */
    public static final String LEVEL_TAG = "ultima-nexus.logging.level";

    /**
     * Low-cardinality observation tag key carrying the resolved
     * arguments flag. Set by the framework's observation convention
     * when the entity carries {@code @Logged(arguments = ...)}; falls
     * through to the runtime {@code ultima-nexus.logging.arguments}
     * property when absent.
     */
    public static final String ARGUMENTS_TAG = "ultima-nexus.logging.arguments";

    /**
     * Low-cardinality observation tag key carrying the resolved entry
     * flag. Set by the framework's observation convention when the
     * entity carries {@code @Logged(entry = ...)}; falls through to
     * the runtime {@code ultima-nexus.logging.entry} property when
     * absent.
     */
    public static final String ENTRY_TAG = "ultima-nexus.logging.entry";

    /**
     * Low-cardinality observation tag key carrying the resolved exit
     * flag. Set by the framework's observation convention when the
     * entity carries {@code @Logged(exit = ...)}; falls through to
     * the runtime {@code ultima-nexus.logging.exit} property when
     * absent.
     */
    public static final String EXIT_TAG = "ultima-nexus.logging.exit";

    /**
     * Low-cardinality observation tag key carrying {@code "true"} or
     * {@code "false"} per the entity's
     * {@code @Logged(operations = ...)} list. The convention sets this
     * tag per observation: {@code "true"} when the operation is in
     * the allow-list (or the list is empty / unset), {@code "false"}
     * when it is explicitly excluded. The handler skips records
     * (other than {@code framework.error}) when this tag is
     * {@code "false"}.
     */
    public static final String OPERATION_ALLOWED_TAG = "ultima-nexus.logging.operation-allowed";

    private ObservationLoggingKeys() {

        // Not instantiable
    }
}
