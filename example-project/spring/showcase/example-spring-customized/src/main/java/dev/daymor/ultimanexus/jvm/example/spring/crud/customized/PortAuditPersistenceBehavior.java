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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehaviorOrder;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;

/**
 * A hand-written {@link PersistenceBehavior} that tallies every write through
 * every generated output port — the customization showcase for the open
 * persistence-behavior extension point.
 *
 * <p>
 * The framework offers three first-party behaviors (retry, read-replica routing,
 * port-boundary metrics) selected per entity through {@code @PersistencePolicy};
 * this bean proves an application can add a fourth of its own without touching a
 * line of generated code. Being a {@code @Component} that implements the SPI is
 * the whole contribution: the framework folds it into every port's chain
 * automatically, applied globally. The {@code @Order} places it in the custom
 * band <em>inside</em> the circuit-breaker slot and <em>outside</em> the retry,
 * so a retried write is counted once per real attempt — demonstrating how a
 * custom behavior orders itself against the built-ins via
 * {@link PersistenceBehaviorOrder}.
 * </p>
 *
 * {@snippet :
 *
 * PortAuditPersistenceBehavior audit = context.getBean(PortAuditPersistenceBehavior.class);
 *
 * long paymentWrites = audit.writeCount("paymentPersistenceAdapter");
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistenceBehavior
 * @since  0.9.0
 */
@Component
@Order(PortAuditPersistenceBehavior.ORDER)
public final class PortAuditPersistenceBehavior implements PersistenceBehavior {

    /** Runs just after the circuit breaker so every attempted write is counted. */
    static final int ORDER = PersistenceBehaviorOrder.CIRCUIT_BREAKER + 100;

    /** Write count per wrapped port bean name. */
    private final Map<String, LongAdder> writes = new ConcurrentHashMap<>();

    @Override
    @SuppressWarnings("checkstyle:IllegalThrows")
    public <T extends @Nullable Object> T around(
        final PersistenceOperationKind kind, final String portName, final PersistenceCallable<T> call)
        throws Exception {

        if (kind == PersistenceOperationKind.WRITE) {

            writes.computeIfAbsent(portName, key -> new LongAdder()).increment();
        }
        return call.call();
    }

    /**
     * Returns how many writes have flowed through the given port.
     *
     * @param  portName the wrapped output-port bean name.
     * @return          the recorded write count, or {@code 0} when none.
     */
    public long writeCount(final String portName) {

        final LongAdder adder = writes.get(portName);

        if (adder == null) {

            return 0;
        }
        return adder.sum();
    }
}
