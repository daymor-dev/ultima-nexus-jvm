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

import net.javacrumbs.shedlock.core.LockProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;
import dev.daymor.ultimanexus.jvm.infrastructure.schedule.lock.shedlock.ShedLockScheduleLockPort;

/**
 * Wires the ShedLock cluster-lock backend behind the neutral
 * {@link ScheduleLockPort}.
 *
 * <p>
 * The port is contributed only when ShedLock is on the classpath and a
 * {@link LockProvider} bean is present, so an application that never chose a
 * lock store stays single-node and pays nothing. With a provider present, a
 * due schedule is claimed before its work starts and several instances
 * sharing the schedules run each one once. Supplying your own
 * {@link ScheduleLockPort} bean replaces this one, and setting
 * {@code ultima-nexus.schedule.lock.enabled=false} opts out without removing
 * the provider.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ScheduleLockPort
 * @see    ScheduleProperties.LockProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(LockProvider.class)
@EnableConfigurationProperties(ScheduleProperties.class)
@ConditionalOnProperty(
    prefix = "ultima-nexus.schedule.lock",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class ScheduleLockAutoConfig {

    /**
     * Contributes the ShedLock-backed schedule lock port.
     *
     * @param  lockProvider the ShedLock provider backing every claim
     * @param  properties   the scheduling properties supplying the lease
     * @return              the schedule lock port.
     */
    @Bean
    @ConditionalOnBean(LockProvider.class)
    @ConditionalOnMissingBean(ScheduleLockPort.class)
    public ScheduleLockPort scheduleLockPort(final LockProvider lockProvider, final ScheduleProperties properties) {

        return new ShedLockScheduleLockPort(lockProvider, properties.lock().lockAtMostFor());
    }
}
