/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.expiry.R2dbcExpiryPurger;

/**
 * Schedules the purges of the account tables on the reactive stack.
 *
 * <p>
 * Registers each purge of {@link AccountRetention} with the scheduling port under its name as a publisher the
 * backend subscribes to on each firing, resolving its policy through {@link ExpiryPolicies} so the operator's
 * {@code ultima-nexus.schedule.tasks.<name>.*} wins over the declared one.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcAccountRetention.register(scheduledTaskPort, databaseClient, Clock.systemUTC(), ExpiryPolicies.declared());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcAccountRetention {

    private R2dbcAccountRetention() {

        // Not instantiable
    }

    /**
     * Registers the purges.
     *
     * {@snippet :
     *
     * R2dbcAccountRetention.register(port, client, Clock.systemUTC(), ExpiryPolicies.declared());
     * }
     *
     * @param port     the scheduling port.
     * @param client   runs the deletes.
     * @param clock    the clock.
     * @param policies resolves the policy of each purge by name.
     */
    public static void register(
        final ScheduledTaskPort port, final DatabaseClient client, final Clock clock, final ExpiryPolicies policies) {

        register(port, client, clock, policies, AccountRetention.purges());
    }

    /**
     * Registers the purges for a configured refresh-token family lifetime, which the sign-in purge keeps its rows
     * for.
     *
     * {@snippet :
     *
     * R2dbcAccountRetention.register(port, client, Clock.systemUTC(), ExpiryPolicies.declared(), Duration.ofDays(30));
     * }
     *
     * @param port           the scheduling port.
     * @param client         runs the deletes.
     * @param clock          the clock.
     * @param policies       resolves the policy of each purge by name.
     * @param familyLifetime the absolute lifetime of a family of refresh tokens.
     */
    public static void register(
        final ScheduledTaskPort port, final DatabaseClient client, final Clock clock, final ExpiryPolicies policies,
        final Duration familyLifetime) {

        register(port, client, clock, policies, AccountRetention.purges(familyLifetime));
    }

    private static void register(
        final ScheduledTaskPort port, final DatabaseClient client, final Clock clock, final ExpiryPolicies policies,
        final List<AccountRetention.Purge> purges) {

        Objects.requireNonNull(port, "port");
        Objects.requireNonNull(policies, "policies");

        purges.forEach(purge -> register(port, client, clock, policies, purge));
    }

    private static void register(
        final ScheduledTaskPort port, final DatabaseClient client, final Clock clock, final ExpiryPolicies policies,
        final AccountRetention.Purge purge) {

        final R2dbcExpiryPurger purger = new R2dbcExpiryPurger(client, clock, purge.target());
        final String name = purge.target().name();

        port.registerReactive(
            ScheduleDefinition.cron(name, AccountRetention.CRON, ZoneId.systemDefault(), Duration.ZERO),
            () -> purger.purge(policies.resolve(name, purge.policy())));
    }
}
