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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import java.lang.reflect.Proxy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.dao.DataAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The JPA part of the bulk wiring: a flush that surfaces a store failure as a Spring data-access exception, wired
 * only when an entity-manager factory exists.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("JpaBulkAutoConfig")
class JpaBulkAutoConfigTest {

    /** The runner of the JPA bulk configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(JpaBulkAutoConfig.class));

    @Test
    @SuppressWarnings("PMD.CloseResource")
    @DisplayName("should surface a failing flush as a data-access exception")
    void shouldSurfaceFailingFlushAsDataAccessException() {

        final EntityManager manager
            = (EntityManager) Proxy.newProxyInstance(Thread.currentThread().getContextClassLoader(), new Class<?>[] {
                EntityManager.class
            }, (proxy, method, arguments) -> {

                throw new PersistenceException("constraint violation");
            });

        assertThatThrownBy(() -> JpaBulkAutoConfig.flush(manager)).isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("should declare no flush when there is no entity-manager factory")
    void shouldDeclareNoFlushWhenThereIsNoEntityManagerFactory() {

        runner.run(context -> assertThat(context).doesNotHaveBean(BulkItemFlush.class)
            .doesNotHaveBean(BulkBatchingDiagnostics.class));
    }
}
