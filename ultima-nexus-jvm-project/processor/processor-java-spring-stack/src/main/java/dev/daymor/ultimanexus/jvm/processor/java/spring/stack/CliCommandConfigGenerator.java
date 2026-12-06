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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.CliDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.cli.SpringCliClassNames;

/**
 * Generates the {@code {Entity}Cli} picocli command group that drives an
 * entity's write use cases from arguments passed on the command line.
 *
 * <p>
 * Emitted only when the entity carries the CLI input adapter (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasCliInput()}).
 * It emits a {@code @Component}-annotated top command named after the
 * entity, holding one nested {@code @Command} subcommand per carried write
 * operation ({@code save}, {@code update}, {@code delete}, ...). Each
 * subcommand injects the entity's serializer and service, builds a
 * {@code CliCommandDispatcher} over the write input ports, and delegates
 * to it — so a command-line write drives the identical use case a
 * controller or a broker message would. The framework's command-line
 * runner registers this command group as a subcommand of the top-level
 * application command.
 * </p>
 *
 * <p>
 * A command line carries no signed-in user, so each subcommand receives the
 * configured {@code CliPrincipal} and acts as it for the command's duration:
 * the principal is bound into the security context, so an {@code @OwnedBy}
 * entity is read and written in its scope, and the dispatcher checks every
 * written model's restricted fields as that principal — such a field is
 * accepted only when the configured principal holds one of its roles, and a
 * create leaving out a required one fails naming it.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new CliCommandConfigGenerator(metadata, "proc.Name").generate();
 *
 * // Produces (abbreviated):
 * // @Component
 * // @Command(name = "dispatch", subcommands = {DispatchCli.Save.class, ...})
 * // public final class DispatchCli implements Callable<Integer> { ... }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @since  0.9.0
 */
public final class CliCommandConfigGenerator {

    /** Simple name suffix of the generated command-group class. */
    private static final String CLI_SUFFIX = "Cli";

    /** Suffix of the generated service the dispatcher binds to. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix of the generated per-entity patch applier the dispatcher binds to. */
    private static final String PATCH_APPLIER_SUFFIX = "PatchApplier";

    /** Annotation member {@code "name"}. */
    private static final String NAME = "name";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Annotation member {@code "subcommands"}. */
    private static final String SUBCOMMANDS_MEMBER = "subcommands";

    /** The class literal naming a subcommand. */
    private static final String SUBCOMMAND_CLASS = "$T.class";

    /** Annotation member {@code "names"}. */
    private static final String NAMES = "names";

    /** Annotation member {@code "required"}. */
    private static final String REQUIRED = "required";

    /** Annotation member {@code "description"}. */
    private static final String DESCRIPTION = "description";

    /** Annotation member {@code "index"}. */
    private static final String INDEX = "index";

    /** The serializer field / parameter name. */
    private static final String SERIALIZER = "serializer";

    /** The service field / parameter name. */
    private static final String SERVICE = "service";

    /** The dispatcher field name each subcommand holds. */
    private static final String DISPATCHER = "dispatcher";

    /** The tenant-binder provider parameter name. */
    private static final String TENANT_BINDER = "tenantBinder";

    /** The patch-applier parameter name. */
    private static final String PATCH_APPLIER = "patchApplier";

    /** The body option field name. */
    private static final String BODY = "body";

    /** The id parameter field name. */
    private static final String ID = "id";

    /** The tenant option field name. */
    private static final String TENANT = "tenant";

    /** The exit code a successful subcommand returns. */
    private static final int SUCCESS_EXIT_CODE = 0;

    /** The {@code null} literal emitted for a disabled operation port. */
    private static final String NULL_LITERAL = "null";

    /** The {@code call} method name overridden on every command. */
    private static final String CALL = "call";

    /** The statement returning an exit code. */
    private static final String RETURN_CODE = "return $L";

    /** Entity metadata supplying the package, names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for the entity's command-line command group.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public CliCommandConfigGenerator(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
    }

    /**
     * Generates the command-line command-group class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final String simpleName = metadata.entitySimpleName();
        final String packageName = metadata.packageName();
        final ClassName cliType = ClassName.get(packageName, simpleName + CLI_SUFFIX);
        final List<Subcommand> subcommands = subcommands();
        final List<CliChildrenCreationCommand> creations = CliChildrenCreationCommand.of(metadata, processorName);
        final Optional<CliBusinessKeyCommand> lookup = CliBusinessKeyCommand.of(metadata);

        final TypeSpec.Builder type = TypeSpec.classBuilder(cliType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addSuperinterface(ParameterizedTypeName.get(ClassName.get(Callable.class), ClassName.get(Integer.class)))
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(commandAnnotation(cliType, subcommands, creations, lookup))
            .addAnnotation(generatedAnnotation())
            .addMethod(rootCall());

        for (final Subcommand subcommand: subcommands) {

            type.addType(subcommandType(subcommand));
        }

        for (final CliChildrenCreationCommand creation: creations) {

            type.addType(creation.type());
        }
        lookup.ifPresent(command -> type.addType(command.type()));
        return JavaFile.builder(packageName, type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private AnnotationSpec commandAnnotation(
        final ClassName cliType, final List<Subcommand> subcommands, final List<CliChildrenCreationCommand> creations,
        final Optional<CliBusinessKeyCommand> lookup) {

        final AnnotationSpec.Builder builder = AnnotationSpec.builder(SpringCliClassNames.COMMAND)
            .addMember(NAME, "$S", commandName())
            .addMember(DESCRIPTION, "$S", "Command-line access to " + metadata.entitySimpleName() + ".");

        for (final Subcommand subcommand: subcommands) {

            builder.addMember(SUBCOMMANDS_MEMBER, SUBCOMMAND_CLASS, cliType.nestedClass(subcommand.typeName));
        }

        for (final CliChildrenCreationCommand creation: creations) {

            builder.addMember(SUBCOMMANDS_MEMBER, SUBCOMMAND_CLASS, cliType.nestedClass(creation.typeName()));
        }
        lookup.ifPresent(command -> builder.addMember(SUBCOMMANDS_MEMBER, SUBCOMMAND_CLASS,
            cliType.nestedClass(command.typeName())));
        return builder.build();
    }

    private MethodSpec rootCall() {

        return MethodSpec.methodBuilder(CALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(Integer.class)
            .addStatement(RETURN_CODE, SUCCESS_EXIT_CODE)
            .build();
    }

    private TypeSpec subcommandType(final Subcommand subcommand) {

        final TypeName idType = metadata.idType().box();
        final ClassName modelType = DomainTypes.domainOf(metadata);
        final ClassName serviceType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
        final ParameterizedTypeName dispatcherType
            = ParameterizedTypeName.get(SpringCliClassNames.CLI_COMMAND_DISPATCHER, idType, modelType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(subcommand.typeName)
            .addModifiers(Modifier.STATIC, Modifier.FINAL)
            .addSuperinterface(ParameterizedTypeName.get(ClassName.get(Callable.class), ClassName.get(Integer.class)))
            .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.COMMAND)
                .addMember(NAME, "$S", subcommand.commandName)
                .addMember(DESCRIPTION, "$S", subcommand.description)
                .build())
            .addField(FieldSpec.builder(dispatcherType, DISPATCHER, Modifier.PRIVATE, Modifier.FINAL).build());

        appendOptionFields(builder, subcommand);
        builder.addMethod(subcommandConstructor(subcommand, idType, modelType, serviceType));
        builder.addMethod(subcommandCall(subcommand));
        return builder.build();
    }

    private void appendOptionFields(final TypeSpec.Builder builder, final Subcommand subcommand) {

        if (subcommand.needsId) {

            builder.addField(FieldSpec.builder(ClassName.get(String.class), ID, Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.PARAMETERS)
                    .addMember(INDEX, "$S", "0")
                    .addMember(DESCRIPTION, "$S", "The target entity id.")
                    .build())
                .build());
        }

        if (subcommand.needsBody) {

            builder.addField(FieldSpec.builder(ClassName.get(String.class), BODY, Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.OPTION)
                    .addMember(NAMES, "$S", "--body")
                    .addMember(NAMES, "$S", "-b")
                    .addMember(REQUIRED, "$L", true)
                    .addMember(DESCRIPTION, "$S", "The JSON request body.")
                    .build())
                .build());
        }
        builder.addField(FieldSpec.builder(ClassName.get(String.class), TENANT, Modifier.PRIVATE)
            .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.OPTION)
                .addMember(NAMES, "$S", "--tenant")
                .addMember(DESCRIPTION, "$S", "The tenant to bind for the command.")
                .build())
            .build());
    }

    private MethodSpec subcommandConstructor(
        final Subcommand subcommand, final TypeName idType, final ClassName modelType, final ClassName serviceType) {

        final ParameterizedTypeName serializerType
            = ParameterizedTypeName.get(SpringCliClassNames.BASE_SERIALIZER, ClassName.get(String.class));
        final ParameterizedTypeName tenantBinderProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringCliClassNames.INBOUND_TENANT_BINDER);

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addParameter(serializerType, SERIALIZER)
            .addParameter(serviceType, SERVICE);

        final boolean patch = subcommand == Subcommand.PATCH;
        CodeBlock applierArg = CodeBlock.of(NULL_LITERAL);

        if (patch) {

            constructor.addParameter(
                ClassName.get(metadata.packageName(), metadata.entitySimpleName() + PATCH_APPLIER_SUFFIX),
                PATCH_APPLIER);
            applierArg = CodeBlock.of("new $T<>($N, $T.class)", SpringClassNames.PATCH_BINDING, PATCH_APPLIER,
                PatchApplierGenerator.partialType(metadata));
        }
        constructor.addParameter(tenantBinderProvider, TENANT_BINDER);
        final CommandFieldAccessEmission fieldAccess = new CommandFieldAccessEmission(metadata, modelType);
        constructor.addParameter(CommandFieldAccessEmission.validatorsParameter());

        InboundActingEmission.addParameters(constructor, SpringCliClassNames.CLI_PRINCIPAL);
        final CodeBlock actingRoles = InboundActingEmission.actingRoles(SpringCliClassNames.CLI_PRINCIPAL);

        return constructor
            .addStatement("this.$N = new $T<>($N, $T.class, $L, new $T<>($L), $L, $L,\n$L)", DISPATCHER,
                SpringCliClassNames.CLI_COMMAND_DISPATCHER, SERIALIZER, modelType, idParser(idType),
                SpringCliClassNames.CLI_WRITE_PORTS, ports(subcommand), applierArg,
                InboundActingEmission.tenantBinder(TENANT_BINDER, SpringCliClassNames.CLI_PRINCIPAL),
                fieldAccess.writeChecks(actingRoles))
            .build();
    }

    private MethodSpec subcommandCall(final Subcommand subcommand) {

        final MethodSpec.Builder call = MethodSpec.methodBuilder(CALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(Integer.class);

        call.addStatement(subcommand.dispatchStatement, DISPATCHER);
        return call.addStatement(RETURN_CODE, SUCCESS_EXIT_CODE).build();
    }

    private CodeBlock ports(final Subcommand subcommand) {

        return CodeBlock.join(List.of(portArg(subcommand, Subcommand.SAVE), portArg(subcommand, Subcommand.UPDATE),
            portArg(subcommand, Subcommand.DELETE), portArg(subcommand, Subcommand.RESTORE),
            portArg(subcommand, Subcommand.PATCH)), ", ");
    }

    private CodeBlock portArg(final Subcommand subcommand, final Subcommand slot) {

        if (subcommand == slot) {

            return CodeBlock.of("$N", SERVICE);
        }
        return CodeBlock.of(NULL_LITERAL);
    }

    private List<Subcommand> subcommands() {

        final List<Subcommand> subcommands = new ArrayList<>();

        if (carries(CrudOperation.SAVE, metadata.operations().exposesSave())) {

            subcommands.add(Subcommand.SAVE);
        }

        if (carries(CrudOperation.UPDATE_BY_ID, metadata.operations().hasUpdateById())) {

            subcommands.add(Subcommand.UPDATE);
        }

        if (carries(CrudOperation.DELETE_BY_ID, metadata.operations().hasDeleteById())) {

            subcommands.add(Subcommand.DELETE);
        }

        if (metadata.restorable() && carries(CrudOperation.DELETE_BY_ID, metadata.operations().hasDeleteById())) {

            subcommands.add(Subcommand.RESTORE);
        }

        if (carriesPatch()) {

            subcommands.add(Subcommand.PATCH);
        }
        return subcommands;
    }

    private boolean carriesPatch() {

        return metadata.operations().hasPatchById()
            && metadata.adapterPlan().hasJpaOutput()
            && metadata.adapterPlan().carriesCliOperation(CrudOperation.PATCH_BY_ID);
    }

    private boolean carries(final CrudOperation operation, final boolean enabledOnCore) {

        return enabledOnCore && metadata.adapterPlan().carriesCliOperation(operation);
    }

    private String commandName() {

        final CliDirective directive = metadata.adapterPlan().cliDirective();

        if (directive != null && !directive.command().isEmpty()) {

            return directive.command();
        }
        return metadata.entitySimpleName().toLowerCase(Locale.ROOT);
    }

    private static CodeBlock idParser(final TypeName idType) {

        final TypeName boxed = idType.box();

        if (boxed.equals(ClassName.get("java.util", "UUID"))) {

            return CodeBlock.of("$T::fromString", boxed);
        }

        if (boxed.equals(ClassName.get(String.class))) {

            return CodeBlock.of("$T.identity()", ClassName.get("java.util.function", "Function"));
        }
        return CodeBlock.of("$T::valueOf", boxed);
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    /** The write subcommands the CLI command group can carry. */
    private enum Subcommand {

        /** The save subcommand — a body, no id. */
        SAVE("Save", "save", "Save a new entity.", true, false, "$N.onSave(body, tenant)"),

        /** The update subcommand — an id and a body. */
        UPDATE("Update", "update", "Update the entity with the given id.", true, true, "$N.onUpdate(id, body, tenant)"),

        /** The delete subcommand — an id, no body. */
        DELETE("Delete", "delete", "Delete the entity with the given id.", false, true, "$N.onDelete(id, tenant)"),

        /** The restore subcommand — an id, no body. */
        RESTORE(
            "Restore", "restore", "Restore the soft-deleted entity with the given id.", false, true,
            "$N.onRestore(id, tenant)"),

        /** The patch subcommand — an id and a partial body. */
        PATCH(
            "Patch", "patch", "Merge-patch the entity with the given id.", true, true, "$N.onPatch(id, body, tenant)");

        /** The nested-class simple name. */
        private final String typeName;

        /** The picocli subcommand name. */
        private final String commandName;

        /** The subcommand usage description. */
        private final String description;

        /** Whether the subcommand takes a JSON body option. */
        private final boolean needsBody;

        /** Whether the subcommand takes an id parameter. */
        private final boolean needsId;

        /** The dispatch statement delegating to the dispatcher. */
        private final String dispatchStatement;

        Subcommand(
            final String type, final String commandName, final String usage, final boolean body, final boolean id,
            final String dispatch) {

            this.typeName = type;
            this.commandName = commandName;
            this.description = usage;
            this.needsBody = body;
            this.needsId = id;
            this.dispatchStatement = dispatch;
        }
    }
}
