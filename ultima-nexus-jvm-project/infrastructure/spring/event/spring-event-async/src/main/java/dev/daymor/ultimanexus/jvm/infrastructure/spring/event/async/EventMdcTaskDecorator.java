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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async;

import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

/**
 * {@link TaskDecorator} that carries the submitting thread's SLF4J
 * {@link MDC} onto the worker thread a task runs on.
 *
 * <p>
 * The framework's asynchronous event executor hands each post-commit
 * event delivery to a separate thread. SLF4J's {@code MDC} is
 * thread-scoped, so the correlation id, authenticated user, tenant
 * identifier, and any other diagnostic keys bound on the request
 * thread are invisible to a log record emitted by the event listener
 * unless they are propagated explicitly. This decorator captures the
 * MDC snapshot at submit time, installs it for the duration of the
 * task, and restores the worker thread's prior state afterwards so a
 * pooled or platform thread reused for an unrelated task does not leak
 * the previous delivery's context.
 * </p>
 *
 * {@snippet :
 * SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor();
 * executor.setTaskDecorator(new EventMdcTaskDecorator());
 * executor.setVirtualThreads(true);
 * }
 *
 * @author Malcolm Rozé
 * @see    TaskDecorator
 * @since  0.9.0
 */
public final class EventMdcTaskDecorator implements TaskDecorator {

    @Override
    @SuppressWarnings("try")
    public Runnable decorate(final Runnable runnable) {

        final @Nullable Map<String, String> captured = MDC.getCopyOfContextMap();

        return () -> {

            try (MdcScope ignored = new MdcScope(captured)) {

                runnable.run();
            }
        };
    }

    private static void applyMdc(final @Nullable Map<String, String> context) {

        if (context == null) {

            MDC.clear();
        } else {

            MDC.setContextMap(context);
        }
    }

    /**
     * Scoped MDC swap: installs the captured context on construction
     * and restores the worker thread's prior state on {@link #close()},
     * so a thrown task still leaves no leaked context behind.
     */
    private static final class MdcScope implements AutoCloseable {

        /** The worker thread's MDC state before the captured context was installed. */
        private final @Nullable Map<String, String> previous;

        MdcScope(final @Nullable Map<String, String> captured) {

            this.previous = MDC.getCopyOfContextMap();
            applyMdc(captured);
        }

        @Override
        public void close() {

            applyMdc(previous);
        }
    }
}
