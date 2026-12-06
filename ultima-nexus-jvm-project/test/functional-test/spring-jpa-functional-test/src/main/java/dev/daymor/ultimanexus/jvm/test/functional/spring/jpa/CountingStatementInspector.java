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

package dev.daymor.ultimanexus.jvm.test.functional.spring.jpa;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.hibernate.resource.jdbc.spi.StatementInspector;

/**
 * Hibernate {@link StatementInspector} that counts SQL statements issued during
 * an explicitly armed measurement window, for deterministic statement-count
 * assertions under parallel test execution.
 *
 * <p>
 * One inspector is installed per application {@link org.hibernate.SessionFactory}
 * (one per cached test context), so {@link HibernateStatisticsTestConfig}
 * resolves the inspector belonging to the entity manager factory under test —
 * concurrent measurements on different contexts never share counting state.
 * Within a single inspector the {@link #measure(Runnable)} window is serialised
 * by a per-instance {@link ReentrantLock}, and {@link #inspect(String)} runs
 * synchronously on the thread that prepares each statement (including the server
 * worker thread that runs a query for an HTTP request). The count is therefore
 * captured at prepare time on the executing thread, before the response is
 * returned, so there is no read-after-write gap across the request thread hop —
 * unlike the global Hibernate {@code Statistics} counter.
 * </p>
 *
 * {@snippet :
 *
 * long count = inspector.measure(() -> repository.findAll());
 * }
 *
 * @author Malcolm Rozé
 * @see    HibernateStatisticsTestConfig
 * @since  0.9.0
 */
@SuppressFBWarnings(
    value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
    justification = "A test-scoped inspector, never serialized despite StatementInspector being Serializable.")
public final class CountingStatementInspector implements StatementInspector {

    /** Serial version UID. */
    private static final long serialVersionUID = 1L;

    /** Serialises this inspector's measurement windows. */
    private final transient ReentrantLock measurementLock = new ReentrantLock();

    /** Counts statements while a measurement is armed. */
    private final transient AtomicLong counter = new AtomicLong();

    /** {@code true} while a measurement window is open. */
    private final transient AtomicBoolean armed = new AtomicBoolean();

    @Override
    public String inspect(final String sql) {

        if (armed.get()) {

            counter.incrementAndGet();
        }
        return sql;
    }

    /**
     * Runs the block with statement counting armed and returns the number of
     * SQL statements Hibernate prepared during it.
     *
     * @param  block the code under measurement.
     * @return       the number of prepared statements issued during the block.
     */
    @SuppressWarnings("checkstyle:RightCurly")
    @SuppressFBWarnings(
        value = "UL_UNRELEASED_LOCK_EXCEPTION_PATH",
        justification = "The lock is released in the finally block on every path; the warning is a "
            + "false positive caused by the formatter's blank line between lock() and try.")
    public long measure(final Runnable block) {

        measurementLock.lock();

        try {

            counter.set(0);
            armed.set(true);
            block.run();
            return counter.get();
        } finally {

            armed.set(false);
            measurementLock.unlock();
        }
    }
}
