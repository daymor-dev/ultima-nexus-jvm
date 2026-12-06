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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.cli.SpringCliClassNames;

/**
 * The {@code find-by-business-key} subcommand of an entity's command group: it prints the row holding a business key.
 *
 * <p>
 * The command takes one positional argument per key property, in key order, typed like the property so picocli
 * converts and refuses a malformed value (usage exit code), and the usual {@code --tenant}. It reads through the
 * entity's service, the same find-by-business-key use case the other transports call, as the configured command-line
 * principal, so an {@code @OwnedBy} or tenant-scoped entity is read in the scope of the principal and the tenant the
 * command names. It prints one line of JSON in the shape a {@code save} body accepts and exits zero, or exits with
 * {@code CliBusinessKeyLookup.NOT_FOUND_EXIT_CODE} when no visible row holds the key.
 * </p>
 *
 * <p>
 * It is carried unless the command group is scoped with {@code operations} to a set that leaves out
 * {@code FIND_BY_ID}, the read of one row, which is the operation name that scopes it.
 * </p>
 *
 * {@snippet :
 *
 * Optional<CliBusinessKeyCommand> command = CliBusinessKeyCommand.of(metadata);
 *
 * // $ app courier find-by-business-key CR-1
 * // {"id":"2f6c...","reference":"CR-1"}
 * }
 *
 * @param  metadata the entity metadata, which declares a business key.
 * @author          Malcolm Rozé
 * @see             CliCommandConfigGenerator
 * @since           0.9.0
 */
record CliBusinessKeyCommand(EntityMetadata metadata) {

    /** The picocli name of the subcommand. */
    static final String COMMAND_NAME = "find-by-business-key";

    /** Suffix of the generated service the lookup binds to. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The lookup the subcommand drives. */
    private static final String LOOKUP = "lookup";

    /** The serializer parameter. */
    private static final String SERIALIZER = "serializer";

    /** The service parameter. */
    private static final String SERVICE = "service";

    /** The tenant-binder parameter. */
    private static final String TENANT_BINDER = "tenantBinder";

    /** The tenant option field. */
    private static final String TENANT = "tenant";

    /** The injected command specification. */
    private static final String SPEC = "spec";

    /** The local variable of a compound key. */
    private static final String KEY = "businessKey";

    /** Annotation member {@code "description"}. */
    private static final String DESCRIPTION = "description";

    /**
     * Returns the subcommand an entity's command group carries, when it carries one.
     *
     * @param  metadata the entity metadata.
     * @return          the subcommand; empty when the entity declares no business key or the command group is scoped
     *                  away from reads.
     */
    static Optional<CliBusinessKeyCommand> of(final EntityMetadata metadata) {

        if (metadata.hasBusinessKey() && metadata.adapterPlan().carriesCliOperation(CrudOperation.FIND_BY_ID)) {

            return Optional.of(new CliBusinessKeyCommand(metadata));
        }
        return Optional.empty();
    }

    /**
     * Returns the nested class's simple name.
     *
     * @return the name.
     */
    String typeName() {

        return "FindByBusinessKey";
    }

    /**
     * Builds the nested subcommand class.
     *
     * @return the type.
     */
    TypeSpec type() {

        final BusinessKeyField key = metadata.businessKey();
        final ParameterizedTypeName lookupType = ParameterizedTypeName.get(SpringCliClassNames.CLI_BUSINESS_KEY_LOOKUP,
            key.keyType().box(), DomainTypes.domainOf(metadata));

        final TypeSpec.Builder type = TypeSpec.classBuilder(typeName())
            .addModifiers(Modifier.STATIC, Modifier.FINAL)
            .addSuperinterface(ParameterizedTypeName.get(ClassName.get(Callable.class), ClassName.get(Integer.class)))
            .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.COMMAND)
                .addMember("name", "$S", COMMAND_NAME)
                .addMember(DESCRIPTION, "$S",
                    "Print the " + metadata.entitySimpleName() + " holding the given business key as JSON.")
                .build())
            .addField(FieldSpec.builder(lookupType, LOOKUP, Modifier.PRIVATE, Modifier.FINAL).build());

        int index = 0;

        for (final BusinessKeyField.Component component: key.components()) {

            type.addField(FieldSpec.builder(component.type().box(), component.fieldName(), Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.PARAMETERS)
                    .addMember("index", "$S", String.valueOf(index))
                    .addMember("paramLabel", "$S", '<' + component.fieldName() + '>')
                    .addMember(DESCRIPTION, "$S", "The " + component.fieldName() + " of the business key.")
                    .build())
                .build());
            index++;
        }
        type.addField(FieldSpec.builder(ClassName.get(String.class), TENANT, Modifier.PRIVATE)
            .addAnnotation(AnnotationSpec.builder(SpringCliClassNames.OPTION)
                .addMember("names", "$S", "--tenant")
                .addMember(DESCRIPTION, "$S", "The tenant to bind for the command.")
                .build())
            .build());
        type.addField(FieldSpec.builder(SpringCliClassNames.COMMAND_SPEC, SPEC, Modifier.PRIVATE)
            .addAnnotation(SpringCliClassNames.SPEC)
            .build());
        return type.addMethod(constructor()).addMethod(call()).build();
    }

    private MethodSpec constructor() {

        final ClassName serviceType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addParameter(ParameterizedTypeName.get(SpringCliClassNames.BASE_SERIALIZER, ClassName.get(String.class)),
                SERIALIZER)
            .addParameter(serviceType, SERVICE)
            .addParameter(
                ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringCliClassNames.INBOUND_TENANT_BINDER),
                TENANT_BINDER);

        InboundActingEmission.addParameters(constructor, SpringCliClassNames.CLI_PRINCIPAL);
        return constructor
            .addStatement("this.$N = new $T<>($N, $N, $L)", LOOKUP, SpringCliClassNames.CLI_BUSINESS_KEY_LOOKUP,
                SERIALIZER, SERVICE,
                InboundActingEmission.tenantBinder(TENANT_BINDER, SpringCliClassNames.CLI_PRINCIPAL))
            .build();
    }

    private MethodSpec call() {

        final MethodSpec.Builder call = MethodSpec.methodBuilder("call")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(Integer.class);
        final BusinessKeyField key = metadata.businessKey();
        final CodeBlock argument;

        if (key.isCompound()) {

            call.addStatement("final $T<$T, $T> $N = new $T<>()", Map.class, String.class, Object.class, KEY,
                LinkedHashMap.class);

            for (final BusinessKeyField.Component component: key.components()) {

                call.addStatement("$N.put($S, $N)", KEY, component.fieldName(), component.fieldName());
            }
            argument = CodeBlock.of("$N", KEY);
        } else {

            argument = CodeBlock.of("$N", key.components().getFirst().fieldName());
        }
        return call
            .addStatement("return $N.run($L, $N, $N.commandLine().getOut(), $N.commandLine().getErr())", LOOKUP,
                argument, TENANT, SPEC, SPEC)
            .build();
    }

    /**
     * Returns the key type the lookup is parameterised with.
     *
     * @return the boxed key type.
     */
    TypeName keyType() {

        return metadata.businessKey().keyType().box();
    }
}
