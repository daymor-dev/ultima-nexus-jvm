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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A single-node {@link InboundMessageLedger} holding the most recent
 * message identifiers in memory.
 *
 * <p>
 * The ledger keeps a bounded window of the identifiers it has seen and
 * discards the oldest once the window is full, so a long-running
 * application cannot grow it without limit. The window only has to outlast
 * a provider's retry schedule, which is minutes rather than days.
 * </p>
 *
 * <p>
 * Being per-instance, it recognises a retry only on the node that handled
 * the original delivery. An application behind a load balancer should
 * supply a shared implementation instead, so a retry routed elsewhere is
 * still recognised.
 * </p>
 *
 * {@snippet :
 *
 * InboundMessageLedger ledger = new InMemoryInboundMessageLedger(10_000);
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundMessageLedger
 * @since  0.9.0
 */
public final class InMemoryInboundMessageLedger implements InboundMessageLedger {

    /** The number of identifiers remembered when none is configured. */
    public static final int DEFAULT_CAPACITY = 10_000;

    /** The identifiers seen so far, oldest first. */
    private final Map<String, Boolean> seen = new LinkedHashMap<>();

    /** Serialises the check-and-record so two deliveries cannot both win. */
    private final Lock guard = new ReentrantLock();

    /** The greatest number of identifiers retained. */
    private final int capacity;

    /**
     * Creates a ledger remembering {@link #DEFAULT_CAPACITY} identifiers.
     */
    public InMemoryInboundMessageLedger() {

        this(DEFAULT_CAPACITY);
    }

    /**
     * Creates a ledger remembering at most {@code capacity} identifiers.
     *
     * @param  capacity                 the size of the retained window.
     * @throws IllegalArgumentException when the capacity is not positive.
     */
    public InMemoryInboundMessageLedger(final int capacity) {

        if (capacity <= 0) {

            throw new IllegalArgumentException("An inbound message ledger must retain at least one identifier.");
        }
        this.capacity = capacity;
    }

    @Override
    public boolean firstSighting(final String messageId) {

        Objects.requireNonNull(messageId, "messageId");
        guard.lock();

        try {

            final boolean unseen = seen.put(messageId, Boolean.TRUE) == null;

            if (unseen) {

                evictOldest();
            }
            return unseen;
        } finally {

            guard.unlock();
        }
    }

    private void evictOldest() {

        final Iterator<String> oldest = seen.keySet().iterator();

        while (seen.size() > capacity && oldest.hasNext()) {

            oldest.next();
            oldest.remove();
        }
    }
}
