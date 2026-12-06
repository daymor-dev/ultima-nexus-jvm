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

/**
 * The command-line input transport runtime.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.CliCommandDispatcher}
 * drives an entity's write use cases from arguments passed on the command
 * line: it rebuilds the model from a JSON body through the application
 * serializer and calls the same write input ports — bundled in
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.CliWritePorts}
 * — that a controller or a broker message would. The generated per-entity
 * picocli command group delegates to this dispatcher, so the CLI transport
 * shares nothing transport-specific with REST or messaging.
 * </p>
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.UltimaNexusCli}
 * is the top-level command the generated entity command groups are nested
 * under, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.SpringCommandFactory}
 * is the picocli {@code IFactory} that resolves command classes as Spring
 * beans — both framework-owned so the transport needs no third-party
 * auto-configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import org.jspecify.annotations.NullMarked;
