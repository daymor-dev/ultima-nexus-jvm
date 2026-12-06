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

package dev.daymor.ultimanexus.jvm.configuration.spring.cli;

import java.util.Set;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.application.contract.event.CliPrincipal;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.SpringCommandFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the CLI auto-config registers the picocli
 * factory and the one-shot runner, honours the enabled toggle, and backs
 * off when the application supplies its own factory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CliAutoConfigTest {

    /** The configured operator's name. */
    private static final String OPERATOR = "payroll-operator";

    /** Boot-context runner with the CLI auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(CliAutoConfig.class));

    @Test
    void shouldRegisterFactoryAndRunnerByDefault() {

        runner.run(context -> {

            assertThat(context.getBean(CommandLine.IFactory.class)).isInstanceOf(SpringCommandFactory.class);
            assertThat(context).hasSingleBean(UltimaNexusCliRunner.class);
        });
    }

    @Test
    void shouldActForRolelessPrincipalWhenDeploymentConfiguresNone() {

        runner.run(context -> assertThat(context.getBean(CliPrincipal.class)).as("unconfigured operator")
            .isEqualTo(CliPrincipal.anonymous()));
    }

    @Test
    void shouldActForConfiguredPrincipalWhenDeploymentNamesOne() {

        runner
            .withPropertyValues("ultima-nexus.cli.principal.name=" + OPERATOR,
                "ultima-nexus.cli.principal.roles=PAYROLL")
            .run(context -> assertThat(context.getBean(CliPrincipal.class)).as("configured operator")
                .isEqualTo(new CliPrincipal(OPERATOR, Set.of("PAYROLL"))));
    }

    @Test
    void shouldNotRegisterRuntimeWhenDisabled() {

        runner.withPropertyValues("ultima-nexus.cli.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(UltimaNexusCliRunner.class));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnFactory() {

        runner.withUserConfiguration(CustomFactoryConfig.class)
            .run(context -> assertThat(context).hasSingleBean(CommandLine.IFactory.class).hasBean("customFactory"));
    }

    @Test
    void shouldCollectEntityCommandGroupsAsRunnerTargets() {

        runner.withUserConfiguration(CommandGroupConfig.class).run(context -> {

            final UltimaNexusCliRunner cliRunner = context.getBean(UltimaNexusCliRunner.class);
            cliRunner.run();
            assertThat(cliRunner.getExitCode()).as("no-argument start does not run a command").isZero();
        });
    }

    @Test
    void shouldEndTheApplicationAfterCommandsUnlessTurnedOff() {

        runner.run(context -> assertThat(context.getBean(CliProperties.class).exitAfterCommand()).isTrue());
        runner.withPropertyValues("ultima-nexus.cli.exit-after-command=false")
            .run(context -> assertThat(context.getBean(CliProperties.class).exitAfterCommand()).isFalse());
    }

    @Configuration
    static class CustomFactoryConfig {

        @Bean
        CommandLine.IFactory customFactory() {

            return CommandLine.defaultFactory();
        }
    }

    @Configuration
    static class CommandGroupConfig {

        @Bean
        SampleCli sampleCli() {

            return new SampleCli();
        }
    }

    @CommandLine.Command(name = "sample")
    static class SampleCli implements Callable<Integer> {

        @Override
        public Integer call() {

            return 0;
        }
    }
}
