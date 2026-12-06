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

import java.util.List;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.application.contract.event.CliPrincipal;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.SpringCommandFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.UltimaNexusCli;

/**
 * Spring Boot auto-configuration wiring the framework's command-line
 * runtime.
 *
 * <p>
 * Registers the {@link SpringCommandFactory} as the picocli
 * {@link CommandLine.IFactory} that resolves generated command beans
 * through the context, and a {@link UltimaNexusCliRunner} that assembles
 * every generated {@code @Command} command-group bean under the top-level
 * command and runs it when the application is started with arguments. The
 * runtime is contributed only when picocli is on the classpath
 * ({@code @ConditionalOnClass(CommandLine.class)}) and
 * {@code ultima-nexus.cli.enabled} is not {@code false}; each bean backs
 * off when the application supplies its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CliProperties
 * @see    SpringCommandFactory
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(CommandLine.class)
@ConditionalOnProperty(prefix = "ultima-nexus.cli", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(CliProperties.class)
public class CliAutoConfig {

    /**
     * Registers the picocli factory resolving command beans through the
     * Spring context.
     *
     * @param  applicationContext the context supplying autowired command
     *                            instances.
     * @return                    the framework's Spring-backed command
     *                            factory.
     */
    @Bean
    @ConditionalOnMissingBean(CommandLine.IFactory.class)
    public CommandLine.IFactory ultimaNexusCommandFactory(final ApplicationContext applicationContext) {

        return new SpringCommandFactory(applicationContext);
    }

    /**
     * Registers the one-shot runner assembling and executing the generated
     * command groups.
     *
     * <p>
     * The command groups are every bean carrying picocli's {@code @Command}
     * except the top-level {@link UltimaNexusCli}, so each generated
     * {@code {Entity}Cli} is registered as a subcommand.
     * </p>
     *
     * @param  commandFactory     the picocli factory resolving command
     *                            beans.
     * @param  applicationContext the context the command-group beans are
     *                            collected from.
     * @param  properties         the command-line configuration; unless
     *                            {@code exit-after-command} is turned off, the
     *                            application ends with the command's status.
     * @return                    the command-line runner.
     */
    @Bean
    @ConditionalOnMissingBean
    public UltimaNexusCliRunner ultimaNexusCliRunner(
        final CommandLine.IFactory commandFactory, final ApplicationContext applicationContext,
        final CliProperties properties) {

        final List<Object> commandGroups = applicationContext.getBeansWithAnnotation(CommandLine.Command.class)
            .values()
            .stream()
            .filter(bean -> !(bean instanceof UltimaNexusCli))
            .toList();

        if (!properties.exitAfterCommand() || !(applicationContext instanceof ConfigurableApplicationContext context)) {

            return new UltimaNexusCliRunner(commandFactory, commandGroups);
        }
        return new UltimaNexusCliRunner(commandFactory, commandGroups, new ProcessExit(context));
    }

    /**
     * Registers the principal the generated commands write as, from
     * {@code ultima-nexus.cli.principal.*}.
     *
     * <p>
     * Holds no role unless the deployment grants some, so a restricted field
     * is never written on the command line by default.
     * </p>
     *
     * @param  properties the command-line configuration naming the
     *                    principal.
     * @return            the configured command-line principal.
     */
    @Bean
    @ConditionalOnMissingBean
    public CliPrincipal ultimaNexusCliPrincipal(final CliProperties properties) {

        return properties.principal().toCliPrincipal();
    }
}
