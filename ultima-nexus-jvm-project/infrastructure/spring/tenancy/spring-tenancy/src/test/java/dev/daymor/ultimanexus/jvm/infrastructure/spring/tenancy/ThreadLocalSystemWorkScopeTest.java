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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ThreadLocalSystemWorkScope}: active only between entering and closing, on the entering thread.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ThreadLocalSystemWorkScopeTest {

    /** The scope under test. */
    private final ThreadLocalSystemWorkScope scope = new ThreadLocalSystemWorkScope();

    @Test
    void shouldBeInactiveWhenNeverEntered() {

        assertThat(scope.active()).isFalse();
    }

    @Test
    void shouldBeActiveUntilTheScopeCloses() {

        final boolean inside;

        try (SystemWorkScope.Scope _ = scope.enter()) {

            inside = scope.active();
        }

        assertThat(inside).isTrue();
        assertThat(scope.active()).isFalse();
    }

    @Test
    void shouldStayActiveUntilTheOutermostScopeCloses() {

        final boolean afterInner;

        try (SystemWorkScope.Scope _ = scope.enter()) {

            scope.enter().close();
            afterInner = scope.active();
        }

        assertThat(afterInner).isTrue();
        assertThat(scope.active()).isFalse();
    }

    @Test
    void shouldStayInactiveOnAnotherThread() throws InterruptedException {

        final boolean[] seen = new boolean[1];

        try (SystemWorkScope.Scope _ = scope.enter()) {

            final Thread other = Thread.ofVirtual().start(() -> seen[0] = scope.active());
            other.join();
        }

        assertThat(seen[0]).isFalse();
    }
}
