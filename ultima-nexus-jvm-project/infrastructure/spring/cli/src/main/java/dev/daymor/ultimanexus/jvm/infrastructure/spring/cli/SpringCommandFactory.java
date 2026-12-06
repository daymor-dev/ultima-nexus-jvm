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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.util.Objects;

import org.springframework.context.ApplicationContext;
import picocli.CommandLine;

/**
 * A picocli {@link CommandLine.IFactory} that resolves command classes as
 * Spring beans, so generated {@code @Command} classes receive their
 * collaborators through the application context.
 *
 * <p>
 * When picocli needs to instantiate a command, this factory asks the
 * {@link ApplicationContext} to autowire a fresh instance so the command's
 * collaborators are injected. Providing this factory in the framework
 * itself keeps the command-line transport free of any third-party
 * Spring-Boot starter and its version coupling.
 * </p>
 *
 * {@snippet :
 *
 * CommandLine.IFactory factory = new SpringCommandFactory(applicationContext);
 *
 * int exitCode = new CommandLine(topCommand, factory).execute(args);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SpringCommandFactory implements CommandLine.IFactory {

    /** The context supplying autowired command instances. */
    private final ApplicationContext applicationContext;

    /**
     * Creates a factory backed by the given application context.
     *
     * @param context the application context, never {@code null}.
     */
    public SpringCommandFactory(final ApplicationContext context) {

        this.applicationContext = Objects.requireNonNull(context, "context");
    }

    @Override
    public <K> K create(final Class<K> cls) {

        return applicationContext.getAutowireCapableBeanFactory().createBean(cls);
    }
}
