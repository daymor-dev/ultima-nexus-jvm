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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.event.SchedulerPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.OverrunPolicy;

/**
 * The {@code ultima-nexus.schedule.*} configuration surface.
 *
 * <p>
 * A schedule is declared in code, which fixes <em>that</em> it runs and gives
 * it a name; the cadence itself belongs to the environment, so it lives here
 * under that name. The same build then runs a task nightly in production and
 * every few seconds in a test without a code change. A value configured for a
 * name always wins over the one declared in code.
 * </p>
 *
 * <p>
 * Setting {@code enabled} to {@code false} — globally or for one schedule —
 * registers nothing, which is how an environment opts out of a task
 * altogether.
 * </p>
 *
 * <p>
 * It also names the principal scheduled runs act as. A run is started by the
 * clock, so no signed-in user exists: the roles and the owner a task writes
 * as are configured here, and decide which rows of an owned entity the task
 * reaches. Unconfigured, the principal holds no role and owns nothing.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.schedule.enabled=true
 * ultima-nexus.schedule.principal.name=housekeeping
 * ultima-nexus.schedule.principal.roles=COURIER
 * ultima-nexus.schedule.tasks.nightly-expiry.cron=0 0 3 * * *
 * ultima-nexus.schedule.tasks.nightly-expiry.zone=Europe/Paris
 * ultima-nexus.schedule.tasks.inbox-poll.fixed-delay=15s
 * ultima-nexus.schedule.tasks.inbox-poll.overrun-policy=skip
 * ultima-nexus.schedule.lock.lock-at-most-for=10m
 * ultima-nexus.schedule.run-timeout=10m
 * }
 *
 * @param  enabled    whether any schedule is registered at all
 * @param  tasks      the per-schedule overrides, keyed by schedule name
 * @param  lock       the cluster-lock settings applied when a lock backend is
 *                    present
 * @param  principal  the principal scheduled runs act as
 * @param  runTimeout the longest a publisher-returning task may run before its subscription is cancelled and
 *                    the run is recorded as failed
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.schedule")
public record ScheduleProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue Map<String, TaskProperties> tasks,
    @DefaultValue LockProperties lock, @DefaultValue Principal principal, @DefaultValue("10m") Duration runTimeout) {

    /**
     * The principal scheduled runs act as.
     *
     * @param  name  the name the principal is known by.
     * @param  roles the roles it holds; empty by default.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    public record Principal(
        @DefaultValue(SchedulerPrincipal.ANONYMOUS_NAME) String name, @DefaultValue Set<String> roles) {

        /**
         * Canonical constructor copying the roles, so the configured set cannot
         * be changed through this record.
         *
         * @param name  the name the principal is known by.
         * @param roles the roles it holds.
         */
        public Principal {

            roles = Set.copyOf(roles);
        }

        /**
         * Returns the configured principal as the scheduler uses it.
         *
         * @return the scheduler principal.
         */
        public SchedulerPrincipal toSchedulerPrincipal() {

            return new SchedulerPrincipal(name, roles);
        }
    }

    /**
     * The cluster-lock settings applied when a lock backend is present.
     *
     * <p>
     * A due schedule claims a lease before the work starts; the lease is
     * bounded so an instance that dies mid-run cannot wedge the schedule
     * forever. Size {@code lockAtMostFor} to comfortably outlast the longest
     * run so a healthy instance is never pre-empted.
     * </p>
     *
     * @param  lockAtMostFor the safety lease held past a run before it
     *                       expires
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record LockProperties(@DefaultValue("10m") Duration lockAtMostFor) {}

    /**
     * The overrides for one named schedule.
     *
     * <p>
     * At most one cadence component may be set. Leaving all three unset keeps
     * the cadence declared in code and overrides only the other members.
     * </p>
     *
     * @param  enabled       whether this schedule is registered
     * @param  cron          the cron expression, or {@code null} to keep the
     *                       declared cadence
     * @param  fixedRate     the period between successive starts, or
     *                       {@code null}
     * @param  fixedDelay    the pause between a run ending and the next
     *                       starting, or {@code null}
     * @param  initialDelay  the pause before the first run, or {@code null}
     * @param  zone          the zone a cron expression is evaluated in, or
     *                       {@code null}
     * @param  overrunPolicy what to do when a run overruns, or {@code null}
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record TaskProperties(
        @DefaultValue("true") boolean enabled, @Nullable String cron, @Nullable Duration fixedRate,
        @Nullable Duration fixedDelay, @Nullable Duration initialDelay, @Nullable String zone,
        @Nullable OverrunPolicy overrunPolicy) {

        /**
         * Returns whether this override names a cadence of its own.
         *
         * @return {@code true} when a cron expression, a rate, or a delay is set.
         */
        public boolean hasCadence() {

            return cron != null && !cron.isBlank() || fixedRate != null || fixedDelay != null;
        }
    }
}
