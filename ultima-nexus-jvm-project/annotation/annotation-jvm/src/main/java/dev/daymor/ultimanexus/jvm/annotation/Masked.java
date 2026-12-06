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
 * Marks a field for PII masking in generated {@code toString},
 * logs, and error responses.
 *
 * <p>
 * The selected {@link MaskStrategy} is applied through the shared
 * {@link MaskApplier} helper, so {@code @Masked} produces the same
 * output shape as {@link RestrictedField#mask()} for the same
 * strategy. A bare {@code @Masked} defaults to
 * {@link MaskStrategy#FULL} (the safe sentinel
 * {@code "***"}).
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Employee(
 *     @Nullable UUID id, String name, @Masked String password,
 *     @Masked(strategy = MaskStrategy.LAST_FOUR) String creditCard,
 *     @Masked(strategy = MaskStrategy.DOMAIN_ONLY) String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    MaskStrategy
 * @see    MaskApplier
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Masked {

    /**
     * Built-in masking strategy applied when the field is rendered
     * in a {@code toString}, log, or error response. Ignored when
     * {@link #custom()} is set to anything other than the
     * {@link MaskFunction.None} sentinel.
     *
     * @return the strategy (default {@link MaskStrategy#FULL})
     */
    MaskStrategy strategy() default MaskStrategy.FULL;

    /**
     * Opt-in escape hatch for user-supplied masking. When set to a
     * concrete {@link MaskFunction} implementation, the framework
     * instantiates it (no-arg constructor) and uses it instead of
     * {@link #strategy()}. Defaults to {@link MaskFunction.None}
     * (use the enum).
     *
     * @return the custom function class, or
     *         {@link MaskFunction.None} to use {@link #strategy()}
     */
    Class<? extends MaskFunction> custom() default MaskFunction.None.class;
}
