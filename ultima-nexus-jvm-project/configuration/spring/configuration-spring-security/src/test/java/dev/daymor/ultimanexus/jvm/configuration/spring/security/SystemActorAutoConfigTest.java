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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveSystemActorRunner;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActorRunner;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SystemActorAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SystemActorAutoConfigTest {

    /** The actor's name. */
    private static final String TAGGER = "tagger";

    /** The context runner. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(SystemActorAutoConfig.class));

    @Test
    void shouldDeclareTheActorsWhenThePropertiesNameThem() {

        runner.withPropertyValues("ultima-nexus.security.system-actors.tagger.roles=ADMIN,USER")
            .run(context -> assertThat(context.getBean(SystemActors.class).require(TAGGER).roles())
                .containsExactly("ADMIN", "USER"));
    }

    @Test
    void shouldRegisterBothRunnersWhenReactorIsPresent() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(SystemActorRunner.class);
            assertThat(context).hasSingleBean(ReactiveSystemActorRunner.class);
        });
    }

    @Test
    void shouldRefuseEveryNameWhenNoActorIsDeclared() {

        runner.run(context -> assertThatThrownBy(() -> context.getBean(SystemActors.class).require(TAGGER))
            .isInstanceOf(IllegalArgumentException.class));
    }

    @Test
    void shouldFailStartupWhenTheDeclaredActorHasNoRole() {

        runner.withPropertyValues("ultima-nexus.security.system-actors.tagger.roles=")
            .run(context -> assertThat(context).hasFailed());
    }
}
