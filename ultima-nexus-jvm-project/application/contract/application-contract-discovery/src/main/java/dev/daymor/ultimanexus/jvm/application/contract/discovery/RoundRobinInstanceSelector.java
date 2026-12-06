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

package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;

/**
 * {@link InstanceSelector} that spreads calls evenly across a service's
 * instances by advancing through them in order.
 *
 * <p>
 * The framework's default strategy, and the one a fleet wants unless it has
 * a reason to prefer another: with several instances behind one logical
 * name, sending every call to the first would leave the rest idle while the
 * first saturates.
 * </p>
 *
 * <p>
 * The cursor is shared across services rather than kept per service. A
 * per-service cursor would spread each service's traffic marginally more
 * evenly, at the cost of a map that grows with every name ever resolved and
 * must be pruned; with a shared cursor the distribution is still uniform
 * over any run of calls, because the instance count divides the cursor
 * independently of which service advanced it.
 * </p>
 *
 * <p>
 * The counter is masked to stay non-negative so the selection survives the
 * cursor overflowing past {@link Integer#MAX_VALUE} in a long-running
 * process — a negative modulus would otherwise index outside the list.
 * </p>
 *
 * {@snippet :
 *
 * InstanceSelector selector = new RoundRobinInstanceSelector();
 *
 * ServiceInstance first = selector.select(instances);
 *
 * ServiceInstance second = selector.select(instances); // the next instance along
 * }
 *
 * @author Malcolm Rozé
 * @see    InstanceSelector
 * @since  0.9.0
 */
public final class RoundRobinInstanceSelector implements InstanceSelector {

    /** Mask clearing the sign bit so the cursor stays non-negative across overflow. */
    private static final int NON_NEGATIVE_MASK = Integer.MAX_VALUE;

    /** The candidate count below which rotating is pointless. */
    private static final int SINGLE_CANDIDATE = 1;

    /** The shared rotating cursor. */
    private final AtomicInteger cursor = new AtomicInteger();

    @Override
    public @Nullable ServiceInstance select(final List<ServiceInstance> instances) {

        if (instances.isEmpty()) {

            return null;
        }

        if (instances.size() == SINGLE_CANDIDATE) {

            return instances.getFirst();
        }

        return instances.get((cursor.getAndIncrement() & NON_NEGATIVE_MASK) % instances.size());
    }
}
