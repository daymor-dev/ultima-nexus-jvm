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
import org.springframework.data.repository.core.support.RepositoryFactoryBeanSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link RepositoryBootstrapTenantScope}: the scope is open only while a Spring Data repository is
 * being initialised.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RepositoryBootstrapTenantScopeTest {

    /** The bean name the container passes. */
    private static final String NAME = "noteRepository";

    /** The scope under test. */
    private final RepositoryBootstrapTenantScope scope = new RepositoryBootstrapTenantScope();

    @Test
    void shouldBeClosedOutsideAnyRepositoryInitialisation() {

        assertThat(scope.active()).isFalse();
    }

    @Test
    void shouldOpenWhileRepositoryFactoryBeanInitialises() {

        final Object factoryBean = mock(RepositoryFactoryBeanSupport.class);

        scope.postProcessBeforeInitialization(factoryBean, NAME);
        final boolean during = scope.active();
        scope.postProcessAfterInitialization(factoryBean, NAME);

        assertThat(during).isTrue();
        assertThat(scope.active()).isFalse();
    }

    @Test
    void shouldStayClosedForAnyOtherBean() {

        scope.postProcessBeforeInitialization(new Object(), NAME);

        assertThat(scope.active()).isFalse();
    }

    @Test
    void shouldStayOpenUntilTheOutermostRepositoryFinishes() {

        final Object outer = mock(RepositoryFactoryBeanSupport.class);
        final Object inner = mock(RepositoryFactoryBeanSupport.class);

        scope.postProcessBeforeInitialization(outer, NAME);
        scope.postProcessBeforeInitialization(inner, NAME);
        scope.postProcessAfterInitialization(inner, NAME);
        final boolean afterInner = scope.active();
        scope.postProcessAfterInitialization(outer, NAME);

        assertThat(afterInner).isTrue();
        assertThat(scope.active()).isFalse();
    }

    @Test
    void shouldStayClosedOnAnotherThread() throws InterruptedException {

        final Object factoryBean = mock(RepositoryFactoryBeanSupport.class);
        final boolean[] seen = new boolean[1];
        scope.postProcessBeforeInitialization(factoryBean, NAME);

        final Thread other = Thread.ofVirtual().start(() -> seen[0] = scope.active());
        other.join();
        scope.postProcessAfterInitialization(factoryBean, NAME);

        assertThat(seen[0]).isFalse();
    }
}
