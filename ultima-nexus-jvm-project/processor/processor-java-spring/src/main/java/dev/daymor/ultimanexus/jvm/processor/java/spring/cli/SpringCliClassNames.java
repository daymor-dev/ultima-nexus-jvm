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

package dev.daymor.ultimanexus.jvm.processor.java.spring.cli;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the picocli and CLI-runtime
 * types emitted into generated command-line code.
 *
 * <p>
 * Mirrors the {@code SpringEventClassNames} convention: the CLI command
 * generator references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs, so the layering and
 * inline-FQN rules stay satisfied.
 * </p>
 *
 * {@snippet :
 * TypeSpec.classBuilder("DispatchCli").addAnnotation(SpringCliClassNames.COMMAND);
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasCliInput()
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringCliClassNames {

    /** picocli {@code @Command} — declares a command or subcommand. */
    public static final ClassName COMMAND = ClassName.get(Packages.PICOCLI, Packages.COMMAND_LINE, "Command");

    /** picocli {@code @Option} — a named command-line option. */
    public static final ClassName OPTION = ClassName.get(Packages.PICOCLI, Packages.COMMAND_LINE, "Option");

    /** picocli {@code @Parameters} — a positional command-line parameter. */
    public static final ClassName PARAMETERS = ClassName.get(Packages.PICOCLI, Packages.COMMAND_LINE, "Parameters");

    /** picocli {@code @Spec} — injects the command's own specification, which names its output streams. */
    public static final ClassName SPEC = ClassName.get(Packages.PICOCLI, Packages.COMMAND_LINE, "Spec");

    /** picocli {@code CommandSpec} — the specification of a running command. */
    public static final ClassName COMMAND_SPEC
        = ClassName.get(Packages.PICOCLI, Packages.COMMAND_LINE, "Model", "CommandSpec");

    /** {@code CliBusinessKeyLookup} — reads one row by its business key and prints it. */
    public static final ClassName CLI_BUSINESS_KEY_LOOKUP = ClassName.get(Packages.CLI, "CliBusinessKeyLookup");

    /** {@code CliCommandDispatcher} — drives the write use cases from command-line arguments. */
    public static final ClassName CLI_COMMAND_DISPATCHER = ClassName.get(Packages.CLI, "CliCommandDispatcher");

    /** {@code CliChildrenCreationDispatcher} — drives the creation of a parent with its children. */
    public static final ClassName CHILDREN_CLI_DISPATCHER
        = ClassName.get(Packages.CLI, "CliChildrenCreationDispatcher");

    /** {@code CliWritePorts} — the write use-case ports the CLI dispatcher drives, bundled. */
    public static final ClassName CLI_WRITE_PORTS = ClassName.get(Packages.CLI, "CliWritePorts");

    /** {@code BaseSerializer} — deserializes the JSON body into the model. */
    public static final ClassName BASE_SERIALIZER = ClassName.get(Packages.ADAPTER_SERIALIZER, "BaseSerializer");

    /** {@code InboundTenantBinder} — re-establishes the command's tenant. */
    public static final ClassName INBOUND_TENANT_BINDER = ClassName.get(Packages.CONTRACT_EVENT, "InboundTenantBinder");

    /** {@code CliPrincipal} — the configured principal command-line writes are made as. */
    public static final ClassName CLI_PRINCIPAL = ClassName.get(Packages.CONTRACT_EVENT, "CliPrincipal");

    private SpringCliClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to
     * mirror the {@code SpringEventClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** picocli root package supplying the command annotations. */
        static final String PICOCLI = "picocli";

        /** The picocli {@code CommandLine} enclosing-type simple name shared by the annotation types. */
        static final String COMMAND_LINE = "CommandLine";

        /** Infrastructure package of the command-line input runtime. */
        static final String CLI = "dev.daymor.ultimanexus.jvm.infrastructure.spring.cli";

        /** Adapter package supplying the {@code BaseSerializer}. */
        static final String ADAPTER_SERIALIZER = "dev.daymor.ultimanexus.jvm.adapter.serializer";

        /** Application-layer event contract package supplying {@code InboundTenantBinder}. */
        static final String CONTRACT_EVENT = "dev.daymor.ultimanexus.jvm.application.contract.event";

        private Packages() {

            // Not instantiable
        }
    }
}
