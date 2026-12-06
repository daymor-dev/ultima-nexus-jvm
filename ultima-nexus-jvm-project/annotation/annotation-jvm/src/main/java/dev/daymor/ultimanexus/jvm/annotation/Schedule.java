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
 * Runs a use case on a schedule.
 *
 * <p>
 * A schedule is a driving (input) adapter, a peer of REST, messaging,
 * and CLI: the clock triggers the same generated use case those
 * transports do. Place {@code @Schedule} on an {@link Action} method to
 * declare the cadence that method should run at.
 * </p>
 *
 * <p>
 * The framework generates a {@code {Entity}ScheduleRegistrar} that binds
 * the annotated method's use case to the scheduling port, so the method
 * fires on its cadence with no wiring of your own. A malformed
 * {@link #cron()} expression is reported while the project compiles rather
 * than at the first missed run.
 * </p>
 *
 * <p>
 * Only a method a clock can call on its own can be scheduled: a
 * {@code static} action or a bulk one
 * ({@code @Action(bulk = true)}), both of which run across the set. An
 * action on a single entity cannot be scheduled — a scheduled run carries
 * no request and therefore no entity to act on — and declaring one is
 * reported as a build error.
 * </p>
 *
 * <p>
 * A schedule fires with no tenant. On a {@link TenantScoped} entity the
 * use case therefore runs once for every tenant the application's
 * {@code TenantDirectory} bean lists, with that tenant bound, so each run
 * reaches only its own tenant's rows; a tenant whose run fails does not
 * keep the next one from running, and the application refuses to start
 * without a directory.
 * </p>
 *
 * <p>
 * The annotation names the schedule; the cadence itself is operator
 * tunable. Give {@link #name()} and configure the expression under
 * {@code ultima-nexus.schedule.<name>.*} so the same build runs
 * nightly in production and every few seconds in a test, or set
 * {@link #cron()} / {@link #fixedRate()} / {@link #fixedDelay()} here
 * for a fixed cadence. A configured value always wins over the
 * declared one.
 * </p>
 *
 * <p>
 * On a single node the schedule fires on every instance. Where the
 * application is clustered and a run must happen once across the
 * cluster, enable the locking backend under
 * {@code ultima-nexus.schedule.lock.*}; the declaration here does not
 * change.
 * </p>
 *
 * {@snippet :
 *
 * @Action(bulk = true)
 * @Schedule(name = "nightly-expiry", cron = "0 0 2 * * *")
 * public Order expire() {
 *
 *     // applied at 02:00 every day to every matching order
 *     return new Order(id, reference, OrderStatus.EXPIRED);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    Action
 * @since  0.9.0
 */
@Target({
    ElementType.METHOD, ElementType.TYPE
})
@Retention(RetentionPolicy.CLASS)
public @interface Schedule {

    /**
     * The logical schedule name, resolved at runtime from
     * {@code ultima-nexus.schedule.<name>.*}. Empty derives the name
     * from the annotated element.
     *
     * @return the logical schedule name.
     */
    String name() default "";

    /**
     * The cron expression the use case fires on, in Spring's six-field
     * form. Empty selects {@link #fixedRate()} or
     * {@link #fixedDelay()} instead.
     *
     * @return the cron expression.
     */
    String cron() default "";

    /**
     * The fixed period between the start of successive runs, in
     * milliseconds. A run that overruns the period starts the next one
     * as soon as it finishes. Non-positive leaves the rate unset.
     *
     * @return the fixed rate in milliseconds.
     */
    long fixedRate() default -1;

    /**
     * The fixed pause between the end of a run and the start of the
     * next, in milliseconds. Non-positive leaves the delay unset.
     *
     * @return the fixed delay in milliseconds.
     */
    long fixedDelay() default -1;

    /**
     * The delay before the first run, in milliseconds.
     *
     * @return the initial delay in milliseconds.
     */
    long initialDelay() default 0;

    /**
     * The time zone the {@link #cron()} expression is evaluated in.
     * Empty uses the server's zone.
     *
     * @return the time-zone id.
     */
    String zone() default "";
}
