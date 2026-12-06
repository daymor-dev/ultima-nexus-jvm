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
 * Enables Micrometer observability on generated service methods.
 *
 * <p>
 * Generates {@code @io.micrometer.observation.annotation.Observed}
 * on service methods with framework-standard span naming
 * ({@code entity.operation}).
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Observed
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.ANNOTATION_TYPE
})
@Retention(RetentionPolicy.CLASS)
public @interface Observed {

    /**
     * Whether to generate metrics (counters, timers).
     *
     * @return true to enable metrics (default true)
     */
    boolean metrics() default true;

    /**
     * Whether to generate tracing spans.
     *
     * @return true to enable tracing (default true)
     */
    boolean tracing() default true;

    /**
     * Custom span name prefix.
     *
     * @return the span name, or empty for auto-derived from entity
     */
    String spanName() default "";

    /**
     * Additional observation tags.
     *
     * @return tag key=value pairs
     */
    String[] tags() default {};

    /**
     * The operations to observe for this entity.
     *
     * <p>
     * An empty array (the default) observes <strong>every</strong>
     * generated operation. Listing operations restricts observation
     * to just those — for example
     * {@code @Observed(operations = {ObservedOperation.SAVE, ObservedOperation.DELETE_BY_ID})}
     * observes only {@code save} and {@code deleteById}. The
     * restriction is applied at compile time: the generator only
     * weaves the observation join point onto the selected
     * operations, so the unselected ones carry no observation cost
     * at all.
     * </p>
     *
     * <p>
     * {@link ObservedOperation} is the complete observable surface —
     * the core CRUD reads and writes plus the bulk and
     * filtered-write operations — so any generated operation can be
     * named here regardless of which feature annotation produced it.
     * </p>
     *
     * @return the operations to observe, or empty for all.
     */
    ObservedOperation[] operations() default {};
}
