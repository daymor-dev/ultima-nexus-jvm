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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.CliDirective;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;

/**
 * Emits {@code {Entity}CliFT} — the functional test for a command-line-driven
 * entity that publishes no HTTP controller.
 *
 * <p>
 * An {@code @ExposeCli} entity is written by executing the generated
 * {@code {command} save --body {...}} subcommand, so its functional test cannot
 * use the HTTP client the {@link EntityFunctionalTestEmitter} builds. This
 * emitter produces a command-line-shaped test instead: a {@code @SpringBootTest}
 * that assembles the framework's command tree in-process and implements
 * {@code FTCliWriteTest} over the picocli factory, asserting the write against
 * the real table. It runs only when the save operation is carried over the
 * command line and the entity persists to a relational store.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityFunctionalTestEmitter
 * @since  0.9.0
 */
public final class EntityCliFunctionalTestEmitter {

    /** The suffix appended to the entity name for the generated CLI test class. */
    private static final String CLI_FT_SUFFIX = "CliFT";

    /** The {@code @Import} {@code value}-style member name. */
    private static final String VALUE_MEMBER = "value";

    /** The {@code @SpringBootTest} member carrying inline properties. */
    private static final String PROPERTIES_MEMBER = "properties";

    /** The picocli factory field name. */
    private static final String FACTORY_FIELD = "commandFactory";

    /** The application-context field name. */
    private static final String CONTEXT_FIELD = "applicationContext";

    /** The data source field name. */
    private static final String DATA_SOURCE_FIELD = "dataSource";

    private EntityCliFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the command-line functional test for a CLI-driven entity, or
     * {@code null} when no command-line write surface applies.
     *
     * @param  metadata      the entity metadata
     * @param  processorName the processor name stamped on the generated class
     * @param  profile       the resolved test-profile configuration
     * @return               the file, or {@code null} when the suite does not
     *                       apply
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        if (!saveCarried(metadata)) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(metadata.entitySimpleName() + CLI_FT_SUFFIX)
            .addJavadoc("Functional test for {@link $T} driven over the command-line transport.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(springBootTest(metadata))
            .addAnnotation(importConfigs())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterface(SpringTestClassNames.FT_CLI_WRITE_TEST);
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);

        addFields(typeBuilder);
        addHooks(typeBuilder, metadata);
        addBusinessKeyLookup(typeBuilder, metadata);
        addTenantHooks(typeBuilder, metadata);

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * Returns whether the command-line write suite applies — the entity carries a
     * command-line save over a relational store the write can be asserted against.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the command-line write suite applies
     */
    public static boolean saveCarried(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasCliInput()
            && metadata.adapterPlan().hasRelationalStore()
            && metadata.operations().exposesSave()
            && metadata.adapterPlan().carriesCliOperation(CrudOperation.SAVE);
    }

    // A restricted field is written on the command line only as a configured principal holding its
    // role, so the suite grants its principal those roles rather than sending a body nobody could save.
    private static AnnotationSpec springBootTest(final EntityMetadata metadata) {

        final AnnotationSpec.Builder annotation = SuiteWebStack.servingEntity(metadata.adapterPlan()).springBootTest();

        for (final String property: CommandPrincipalSuite.principalProperties(metadata,
            CommandPrincipalSuite.CLI_NAME_PROPERTY, CommandPrincipalSuite.CLI_ROLES_PROPERTY)) {

            annotation.addMember(PROPERTIES_MEMBER, "$S", property);
        }
        return annotation.build();
    }

    private static AnnotationSpec importConfigs() {

        return AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
            .addMember(VALUE_MEMBER, "$T.class", SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG)
            .build();
    }

    private static void addFields(final TypeSpec.Builder typeBuilder) {

        typeBuilder.addField(autowired(SpringTestClassNames.PICOCLI_FACTORY, FACTORY_FIELD));
        typeBuilder.addField(autowired(SpringTestClassNames.APPLICATION_CONTEXT, CONTEXT_FIELD));
        typeBuilder.addField(autowired(SpringTestClassNames.DATA_SOURCE, DATA_SOURCE_FIELD));
    }

    private static void addHooks(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        typeBuilder.addMethod(getter("getCommandFactory", SpringTestClassNames.PICOCLI_FACTORY, FACTORY_FIELD));
        typeBuilder.addMethod(getter("getApplicationContext", SpringTestClassNames.APPLICATION_CONTEXT, CONTEXT_FIELD));
        typeBuilder.addMethod(getter("getDataSource", SpringTestClassNames.DATA_SOURCE, DATA_SOURCE_FIELD));
        typeBuilder.addMethod(stringGetter("getCommandName", commandName(metadata)));
        typeBuilder.addMethod(stringGetter("getTableName", NamingConventions.toSnakeCase(metadata.entitySimpleName())));
        typeBuilder.addMethod(stringGetter("getSaveBody", CommandPrincipalSuite.saveBody(metadata)));
    }

    /**
     * Returns whether the lookup suite applies: the command group carries the {@code find-by-business-key}
     * subcommand and the key is one the generated save body writes with a value the suite can read back.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the lookup suite applies
     */
    public static boolean lookupCarried(final EntityMetadata metadata) {

        return saveCarried(metadata)
            && metadata.adapterPlan().carriesCliOperation(CrudOperation.FIND_BY_ID)
            && BusinessKeyAccessMethods.reproducible(metadata);
    }

    // The saved key and an absent one, as the arguments the subcommand reads them from.
    private static void addBusinessKeyLookup(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        if (!lookupCarried(metadata)) {

            return;
        }
        typeBuilder.addSuperinterface(SpringTestClassNames.FT_CLI_BUSINESS_KEY_TEST);
        typeBuilder.addMethod(
            argumentsGetter("getBusinessKeyArguments", BusinessKeyAccessMethods.sampleValues(metadata, false)));
        typeBuilder.addMethod(
            argumentsGetter("getAbsentBusinessKeyArguments", BusinessKeyAccessMethods.sampleValues(metadata, true)));
    }

    private static MethodSpec argumentsGetter(final String methodName, final List<String> values) {

        final CodeBlock.Builder array = CodeBlock.builder();
        String separator = "";

        for (final String value: values) {

            array.add("$L$S", separator, value);
            separator = ", ";
        }
        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String[].class)
            .addStatement("return new $T[] {$L}", String.class, array.build())
            .build();
    }

    // A tenant-scoped entity's command writes only under the tenant it is given, so the suite names its tenant on
    // every command and asserts the row is recorded under it.
    private static void addTenantHooks(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        if (!TenantTestBinding.applies(metadata)) {

            return;
        }
        TenantTestBinding.addTenantSource(typeBuilder);
        typeBuilder
            .addMethod(stringOverride("getTenant", CodeBlock.of("return $N()", TenantTestBinding.TEST_TENANT_METHOD)));

        if (TenantTestBinding.recordsTenantColumn(metadata)) {

            typeBuilder.addMethod(stringGetter("getTenantColumn", TenantTestBinding.TENANT_COLUMN));
        }
    }

    private static MethodSpec stringOverride(final String methodName, final CodeBlock body) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(body)
            .build();
    }

    private static String commandName(final EntityMetadata metadata) {

        final CliDirective directive = metadata.adapterPlan().cliDirective();

        if (directive != null && !directive.command().isEmpty()) {

            return directive.command();
        }
        return metadata.entitySimpleName().toLowerCase(Locale.ROOT);
    }

    private static FieldSpec autowired(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }

    private static MethodSpec getter(final String methodName, final TypeName type, final String field) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement("return $N", field)
            .build();
    }

    private static MethodSpec stringGetter(final String methodName, final String value) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }
}
