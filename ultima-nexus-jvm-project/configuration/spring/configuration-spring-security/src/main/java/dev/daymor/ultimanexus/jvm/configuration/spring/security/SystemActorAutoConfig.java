/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveSystemActorRunner;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActorRunner;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActors;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSystemActorRunner;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveSpringSystemActorRunner;

/**
 * Wires the system actor registry and the runners job handlers call generated
 * services through.
 *
 * <p>
 * No HTTP path reaches any of these beans' effect: the runners only ever bind an
 * actor declared under {@code ultima-nexus.security.system-actors}, in process, for
 * the duration of the work they are given. An application that declares no actor
 * gets runners that refuse every name.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.security.system-actors.tagger.roles = ADMIN
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(SecurityContextHolder.class)
@EnableConfigurationProperties(SystemActorProperties.class)
public class SystemActorAutoConfig {

    /**
     * Returns the actors declared in the properties.
     *
     * @param  properties the bound properties
     * @return            the registry
     */
    @Bean
    @ConditionalOnMissingBean(SystemActors.class)
    public SystemActors ultimaNexusSystemActors(final SystemActorProperties properties) {

        return properties.toRegistry();
    }

    /**
     * Returns the blocking runner.
     *
     * @param  actors the declared actors
     * @return        the runner
     */
    @Bean
    @ConditionalOnMissingBean(SystemActorRunner.class)
    public SystemActorRunner ultimaNexusSystemActorRunner(final SystemActors actors) {

        return new SpringSystemActorRunner(actors);
    }

    /** The reactive runner, present when Reactor is. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Flux.class)
    static class Reactive {

        /**
         * Returns the reactive runner.
         *
         * @param  actors the declared actors
         * @return        the runner
         */
        @Bean
        @ConditionalOnMissingBean(ReactiveSystemActorRunner.class)
        ReactiveSystemActorRunner ultimaNexusReactiveSystemActorRunner(final SystemActors actors) {

            return new ReactiveSpringSystemActorRunner(actors);
        }
    }
}
