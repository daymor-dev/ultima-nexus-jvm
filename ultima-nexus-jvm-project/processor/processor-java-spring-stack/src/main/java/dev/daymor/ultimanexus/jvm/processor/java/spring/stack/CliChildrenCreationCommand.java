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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.concurrent.Callable;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.cli.SpringCliClassNames;

/**
 * Emits the subcommand that creates a parent together with its children from a
 * command line.
 *
 * <p>
 * It sits in the child's command group, beside {@code save}, and drives the same
 * use case a REST request does through {@code CliChildrenCreationDispatcher}: the
 * {@code --body} names the parent and its children, the {@code --tenant} binds the
 * tenant, and the configured command-line principal acts for the command.
 * </p>
 *
 * {@snippet :
 *
 * TypeSpec subcommand = new CliChildrenCreationCommand(metadata, generator).type();
 *
 * // picocli: ticket create-ticket-with-tasks --body '{"ticket":{...},"tasks":[...]}'
 * }
 *
 * @param  metadata  the child entity metadata.
 * @param  generator the creation the subcommand drives.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
record CliChildrenCreationCommand(EntityMetadata metadata, CommandCreation generator) {

    /** Annotation member {@code "names"}. */
    private static final String NAMES = "names";

    /** Annotation member {@code "description"}. */
    private static final String DESCRIPTION = "description";

    /** The serializer parameter. */
    private static final String SERIALIZER = "serializer";

    /** The use case parameter. */
    private static final String SERVICE = "service";

    /** The tenant-binder parameter. */
    private static final String TENANT_BINDER = "tenantBinder";

    /** The dispatcher field. */
    private static final String DISPATCHER = "dispatcher";

    /** The body field. */
    private static final String BODY = "body";

    /** The tenant field. */
    private static final String TENANT = "tenant";

    /**
     * Returns the subcommands the child's command group carries for the creations its parents declared.
     *
     * @param  metadata      the child entity metadata.
     * @param  processorName the processor name for {@code @Generated}.
     * @return               the subcommands, empty when the child serves no command-line creation.
     */
    static List<CliChildrenCreationCommand> of(final EntityMetadata metadata, final String processorName) {

        return new ChildrenCreationCoordinator(metadata, processorName, note -> {}).cliCreations()
            .stream()
            .map(creation -> new CliChildrenCreationCommand(metadata, creation))
            .toList();
    }

    /**
     * Returns the nested class's simple name.
     *
     * @return the name, for example {@code CreateTicketWithTasks}.
     */
    String typeName() {

        return "Create" + generator.creation().baseName();
    }

    /**
     * Returns the picocli name of the subcommand.
     *
     * @return the name, for example {@code create-ticket-with-tasks}.
     */
    String commandName() {

        return "create-" + NamingConventions.toKebabCase(generator.creation().baseName());
    }

    /**
     * Builds the nested subcommand class.
     *
     * @return the type.
     */
    TypeSpec type() {

        final ClassName command = generator.commandType();
        final ParameterizedTypeName dispatcherType = ParameterizedTypeName
            .get(SpringCliClassNames.CHILDREN_CLI_DISPATCHER, command, generator.parentModel(), generator.childModel());
        final ParameterizedTypeName callable
            = ParameterizedTypeName.get(ClassName.get(Callable.class), ClassName.get(Integer.class));
        final ClassName string = ClassName.get(String.class);

        return TypeSpec.classBuilder(typeName())
            .addModifiers(Modifier.STATIC, Modifier.FINAL)
            .addSuperinterface(callable)
            .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.COMMAND)
                .addMember("name", "$S", commandName())
                .addMember(DESCRIPTION, "$S",
                    "Create a "
                        + generator.creation().parentSource().simpleName()
                        + " together with its "
                        + generator.creation().collection()
                        + '.')
                .build())
            .addField(FieldSpec.builder(dispatcherType, DISPATCHER, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(string, BODY, Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.OPTION)
                    .addMember(NAMES, "$S", "--body")
                    .addMember(NAMES, "$S", "-b")
                    .addMember("required", "$L", true)
                    .addMember(DESCRIPTION, "$S", "The JSON request body.")
                    .build())
                .build())
            .addField(FieldSpec.builder(string, TENANT, Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.OPTION)
                    .addMember(NAMES, "$S", "--tenant")
                    .addMember(DESCRIPTION, "$S", "The tenant to bind for the command.")
                    .build())
                .build())
            .addMethod(constructor(command))
            .addMethod(MethodSpec.methodBuilder("call")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(Integer.class)
                .addStatement("$N.onCreate($N, $N)", DISPATCHER, BODY, TENANT)
                .addStatement("return 0")
                .build())
            .build();
    }

    private MethodSpec constructor(final ClassName command) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addParameter(ParameterizedTypeName.get(SpringCliClassNames.BASE_SERIALIZER, ClassName.get(String.class)),
                SERIALIZER)
            .addParameter(generator.useCaseType(), SERVICE)
            .addParameter(
                ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringCliClassNames.INBOUND_TENANT_BINDER),
                TENANT_BINDER)
            .addParameter(CommandFieldAccessEmission.validatorsParameter());

        InboundActingEmission.addParameters(constructor, SpringCliClassNames.CLI_PRINCIPAL);
        return constructor
            .addStatement("this.$N = new $T<>($N, $T.class, $N::create,\n$L,\n$L,\n$L)", DISPATCHER,
                SpringCliClassNames.CHILDREN_CLI_DISPATCHER, SERIALIZER, command, SERVICE,
                InboundActingEmission.tenantBinder(TENANT_BINDER, SpringCliClassNames.CLI_PRINCIPAL),
                ChildrenCommandChecks.parent(generator),
                ChildrenCommandChecks.child(metadata, generator,
                    InboundActingEmission.actingRoles(SpringCliClassNames.CLI_PRINCIPAL)))
            .build();
    }
}
