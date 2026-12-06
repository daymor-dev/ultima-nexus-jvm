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

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import static org.assertj.core.api.Assertions.assertThat;

class OnEntityEventTest {

    /** The async executor qualifier the meta-annotation pins. */
    private static final String EXECUTOR = "ultimaNexusEventExecutor";

    /** The default handler method inspected by several tests. */
    private static final String DEFAULT_HANDLER = "defaultHandler";

    /** The aliased listener attribute name. */
    private static final String PHASE = "phase";

    @Test
    void shouldComposeAsyncWithTheEventExecutorQualifier() throws NoSuchMethodException {

        final MergedAnnotations merged = mergedAnnotationsOf(DEFAULT_HANDLER);

        assertThat(merged.get(Async.class).getString("value")).isEqualTo(EXECUTOR);
    }

    @Test
    void shouldComposeTransactionalEventListenerBoundToAfterCommitByDefault() throws NoSuchMethodException {

        final MergedAnnotations merged = mergedAnnotationsOf(DEFAULT_HANDLER);

        assertThat(merged.get(TransactionalEventListener.class).getEnum(PHASE, TransactionPhase.class))
            .isEqualTo(TransactionPhase.AFTER_COMMIT);
    }

    @Test
    void shouldAliasPhaseOntoTheUnderlyingListener() throws NoSuchMethodException {

        final MergedAnnotations merged = mergedAnnotationsOf("beforeCommitHandler");

        assertThat(merged.get(TransactionalEventListener.class).getEnum(PHASE, TransactionPhase.class))
            .isEqualTo(TransactionPhase.BEFORE_COMMIT);
    }

    @Test
    void shouldAliasConditionOntoTheUnderlyingListener() throws NoSuchMethodException {

        final MergedAnnotations merged = mergedAnnotationsOf("conditionalHandler");

        assertThat(merged.get(TransactionalEventListener.class).getString("condition"))
            .isEqualTo("#event.type().name() == 'CREATED'");
    }

    private static MergedAnnotations mergedAnnotationsOf(final String methodName) throws NoSuchMethodException {

        final Method method = Handlers.class.getDeclaredMethod(methodName, Object.class);
        return MergedAnnotations.from(method, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY);
    }

    static final class Handlers {

        @OnEntityEvent
        void defaultHandler(final Object event) {

            // no-op handler used only for annotation metadata inspection
        }

        @OnEntityEvent(phase = TransactionPhase.BEFORE_COMMIT)
        void beforeCommitHandler(final Object event) {

            // no-op handler used only for annotation metadata inspection
        }

        @OnEntityEvent(condition = "#event.type().name() == 'CREATED'")
        void conditionalHandler(final Object event) {

            // no-op handler used only for annotation metadata inspection
        }
    }
}
