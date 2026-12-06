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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the persistence auto-config registers the
 * behavior registrar by default, honours the enabled toggle, and only wires
 * the replica-routing behavior when read-replica routing is enabled.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistenceAutoConfigTest {

    /** The registrar bean name from the auto-config. */
    private static final String REGISTRAR = "ultimaNexusPersistenceBehaviorRegistrar";

    /** Boot-context runner with the persistence auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(PersistenceAutoConfig.class));

    @Test
    void shouldRegisterBehaviorRegistrarByDefault() {

        runner.run(context -> assertThat(context).getBean(REGISTRAR).isInstanceOf(BeanPostProcessor.class));
    }

    @Test
    void shouldNotRegisterRuntimeWhenDisabled() {

        runner.withPropertyValues("ultima-nexus.persistence.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(REGISTRAR));
    }

    @Test
    void shouldNotWireReplicaRoutingByDefault() {

        runner.run(context -> assertThat(context).doesNotHaveBean(PersistenceBehavior.class));
    }

    @Test
    void shouldWireReplicaRoutingWhenEnabled() {

        runner.withPropertyValues("ultima-nexus.persistence.read-replica.enabled=true")
            .run(context -> assertThat(context).hasSingleBean(PersistenceBehavior.class));
    }
}
