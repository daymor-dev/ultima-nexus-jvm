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

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.SchedulerPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule.ReactiveSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule.SpringScheduledTaskAdapter;

/**
 * Wires the Spring scheduling backend behind the neutral scheduling port.
 *
 * <p>
 * The port is contributed whenever a {@link TaskScheduler} is available and
 * applies the {@code ultima-nexus.schedule.*} configuration to every
 * registration: a task configured with another cadence is registered on that
 * cadence, and a task or the whole scheduler switched off registers nothing,
 * so the generated registrars start in any environment. Supplying a
 * {@link ScheduledTaskPort} bean of your own — a clustered backend, or a test
 * double that fires ticks by hand — replaces this one, configuration
 * included.
 * </p>
 *
 * <p>
 * Publisher-returning tasks run through the {@link ReactiveInboundPrincipalBinder}
 * when the reactive security runtime contributes one, and are cancelled after
 * {@code ultima-nexus.schedule.run-timeout}.
 * </p>
 *
 * <p>
 * Unless scheduling is disabled, {@link EnableScheduling} is applied so Spring
 * Boot contributes its {@link TaskScheduler} and an application, blocking or
 * reactive, never declares it itself. On Java 21 and later, setting
 * {@code spring.threads.virtual.enabled=true} makes that scheduler run each
 * due task on its own virtual thread, which suits blocking work; the overrun
 * policy carried by each schedule keeps runs from piling up regardless of
 * which scheduler is in use.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ScheduleProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = TaskSchedulingAutoConfiguration.class)
@ConditionalOnClass(TaskScheduler.class)
@EnableConfigurationProperties({
    ScheduleProperties.class, ExpiryProperties.class
})
public class ScheduleAutoConfig {

    /** The lock of a single-node application, which owns every run outright. */
    private static final ScheduleLockPort SINGLE_NODE = definition -> Optional.of(() -> {

        // A single instance owns every run outright, so there is nothing to release.
    });

    /**
     * Contributes the clock the run records are timestamped from.
     *
     * @return the system clock.
     */
    @Bean
    @ConditionalOnMissingBean
    public Clock scheduleClock() {

        return Clock.systemUTC();
    }

    /**
     * Contributes the Spring scheduling backend.
     *
     * <p>
     * A {@link ScheduleLockPort} bean, when one is present, makes each due run
     * claimed before the work starts, so several instances sharing these
     * schedules run each one once. Without one every run belongs to this
     * instance.
     * </p>
     *
     * <p>
     * The scheduler is injected rather than guarded by a bean condition:
     * conditions are evaluated in auto-configuration order, and
     * {@code @EnableScheduling} contributes its scheduler after this class is
     * processed, so a condition here would see no scheduler and silently
     * withhold the port.
     * </p>
     *
     * <p>
     * The port is created only once the database is initialized, and every generated registrar (a {@code @Schedule}
     * or {@code @Expires} declaration) takes the port, so no schedule is registered, and no run can start, before the
     * migration tool has created the tables the tasks and the cluster lock read.
     * </p>
     *
     * @param  taskScheduler  the scheduler the triggers are submitted to
     * @param  clock          the clock the run records are timestamped from
     * @param  lockPort       grants the right to run a due schedule, when
     *                        clustered
     * @param  binder         installs the principal each blocking run acts as, when
     *                        the security runtime provides one
     * @param  reactiveBinder carries the principal into a publisher run, when the
     *                        reactive security runtime provides one
     * @param  principal      the principal each run acts as
     * @param  properties     the schedule configuration, applied to every registration
     * @return                the scheduling port.
     */
    @Bean
    @DependsOnDatabaseInitialization
    @ConditionalOnMissingBean(ScheduledTaskPort.class)
    public ScheduledTaskPort scheduledTaskPort(
        final ObjectProvider<TaskScheduler> taskScheduler, final Clock clock,
        final ObjectProvider<ScheduleLockPort> lockPort, final ObjectProvider<InboundPrincipalBinder> binder,
        final ObjectProvider<ReactiveInboundPrincipalBinder> reactiveBinder, final SchedulerPrincipal principal,
        final ScheduleProperties properties) {

        final TaskScheduler scheduler = taskScheduler.getIfAvailable(this::defaultScheduler);
        final ScheduleLockPort lock = lockPort.getIfAvailable();

        final InboundPrincipalBinder principalBinder = binder.getIfAvailable(InboundPrincipalBinder::noop);

        final ScheduleLockPort effectiveLock = Objects.requireNonNullElse(lock, SINGLE_NODE);
        final ReactiveSettings reactive = new ReactiveSettings(
            reactiveBinder.getIfAvailable(ReactiveInboundPrincipalBinder::noop), properties.runTimeout());

        return new ConfiguredScheduledTaskPort(
            new SpringScheduledTaskAdapter(scheduler, clock, effectiveLock, principalBinder, principal, reactive),
            properties);
    }

    /**
     * Contributes the resolver that applies {@code ultima-nexus.schedule.tasks.<name>.retention|batch-size|
     * max-batches} to the policy an {@code @Expires} purge declares.
     *
     * @param  properties the expiry tuning
     * @return            the resolver, answering the declared policy for a purge nothing is configured for.
     */
    @Bean
    @ConditionalOnMissingBean
    public ExpiryPolicies ultimaNexusExpiryPolicies(final ExpiryProperties properties) {

        return properties.toPolicies();
    }

    /**
     * Contributes the principal scheduled runs act as, from
     * {@code ultima-nexus.schedule.principal.*}.
     *
     * @param  properties the schedule configuration
     * @return            the configured principal, holding no role when none is configured.
     */
    @Bean
    @ConditionalOnMissingBean
    public SchedulerPrincipal ultimaNexusSchedulerPrincipal(final ScheduleProperties properties) {

        return properties.principal().toSchedulerPrincipal();
    }

    /**
     * Supplies a scheduler when the application context has none.
     *
     * <p>
     * Spring Boot contributes a {@code TaskScheduler} only once
     * {@code @EnableScheduling}'s processor is registered, and the ordering
     * of that against this auto-configuration is fragile. Falling back to a
     * scheduler owned here makes the port work whether or not the context
     * already has one, rather than failing to start an application that
     * pulls this module in without scheduling of its own.
     * </p>
     *
     * @return a single-threaded scheduler for the framework's schedules.
     */
    private TaskScheduler defaultScheduler() {

        final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("ultima-nexus-schedule-");
        scheduler.initialize();
        return scheduler;
    }

    /** Turns Spring's scheduling support on, unless scheduling is switched off. */
    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnProperty(
        prefix = "ultima-nexus.schedule",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
    static class SpringSchedulingConfiguration {}
}
