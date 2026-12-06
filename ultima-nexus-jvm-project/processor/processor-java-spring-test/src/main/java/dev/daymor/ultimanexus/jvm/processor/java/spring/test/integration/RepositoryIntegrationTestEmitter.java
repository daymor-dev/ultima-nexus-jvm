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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestInfo;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RequiredParents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;

/**
 * Emits {@code {Entity}RepositoryIT} — a {@code @DataJpaTest} slice
 * test for the generated {@code <Entity>Repository}, implementing the
 * framework's repository test-base contracts whose surface the entity
 * exposes ({@code RepositoryFindByIdTest}, {@code RepositoryExistsByIdTest},
 * {@code RepositorySaveTest}, {@code RepositoryUpdateByIdTest},
 * {@code RepositoryDeleteByIdTest}).
 *
 * <p>
 * Every template method the contracts require is synthesised from the
 * entity record: {@code createEntity()} / {@code createEntityWithoutId()}
 * delegate to the generated {@code {Entity}TestDataBuilder};
 * {@code persistEntity(E)} uses the injected {@code TestEntityManager};
 * {@code mutateEntity(E)} rewrites the first plain string scalar via the
 * Lombok {@code toBuilder()}; {@code buildStaleEntity(E)} returns
 * {@code null} when the entity carries no {@code @Version} column (the
 * optimistic-lock assertion is skipped by the contract's runtime
 * assumption).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class RepositoryIntegrationTestEmitter {

    /** The class-name suffix. */
    private static final String IT_SUFFIX = "RepositoryIT";

    /** The injected field name for the unified repository. */
    private static final String UNIFIED_FIELD = "repository";

    /** The injected field name for the CQRS read repository. */
    private static final String READ_FIELD = "readRepository";

    /** The injected field name for the CQRS write repository. */
    private static final String WRITE_FIELD = "writeRepository";

    /** The injected field name for the slice's test entity manager. */
    private static final String ENTITY_MANAGER_FIELD = "entityManager";

    /** Parameter name for the managed entity passed to mutate / stale-copy helpers. */
    private static final String MANAGED_PARAM = "managed";

    /** The injected field name for the per-thread tenant holder of a tenant-scoped slice. */
    private static final String TENANT_CONTEXT_FIELD = "tenantContext";

    /** The {@code value} member shared by the emitted {@code @Import} and {@code @Qualifier} annotations. */
    private static final String ANNOTATION_VALUE = "value";

    private RepositoryIntegrationTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the repository integration test class.
     *
     * @param  metadata      the entity metadata
     * @param  surfaceFlags  the resolved surface flags
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @param  queryConfig   the resolved query configuration; when it
     *                       carries {@code @Queryable(cqrs = true)} the
     *                       read getters return the read repository and
     *                       the write getters the write repository
     * @param  compositeKey  the composite-key shape when the entity has an
     *                       {@code @EmbeddedId}, or {@code null} for a
     *                       single-column id
     * @return               the file, or {@code null} when the entity
     *                       exposes no repository surface
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final ControllerSurfaceFlags surfaceFlags, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile, final QueryConfig queryConfig,
        @Nullable final CompositeKeyTestInfo compositeKey) {

        final ControllerSurfaceFlags flags = withRepositorySave(metadata, surfaceFlags);
        final List<ClassName> interfaces = collectInterfaces(flags, compositeKey);

        if (interfaces.isEmpty()) {

            return null;
        }
        final boolean cqrs = queryConfig.cqrsEnabled();
        final boolean tenantScoped = metadata.tenantScoped();
        final ClassName entityType = metadata.entityTypeName();
        final ClassName builderType
            = ClassName.get(entityType.packageName(), metadata.entitySimpleName() + "TestDataBuilder");
        final TypeName idType = metadata.persistenceIdType();

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(metadata.entitySimpleName() + IT_SUFFIX)
            .addJavadoc("Repository integration test for {@link $T}.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringTestClassNames.DATA_JPA_TEST)
            .addAnnotation(testDatabaseAnnotation())
            .addAnnotation(importAnnotation(tenantScoped))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterfaces(parameterise(interfaces, idType, entityType));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.INTEGRATION, profile);

        addInjectedState(typeBuilder, metadata, entityType, cqrs, tenantScoped);
        addTenancyLifecycle(typeBuilder, tenantScoped);

        addBaseMethods(typeBuilder, metadata, builderType, idType, entityType, compositeKey);
        addRepositoryGetters(typeBuilder, flags, idType, entityType, cqrs);
        addWritableMethods(typeBuilder, metadata, flags, entityType, compositeKey);

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static AnnotationSpec importAnnotation(final boolean tenantScoped) {

        if (tenantScoped) {

            return AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
                .addMember(ANNOTATION_VALUE, "{$T.class, $T.class, $T.class}",
                    SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG,
                    SpringTestClassNames.ERROR_RESPONSE_AUTO_CONFIG, SpringTestClassNames.TENANCY_DATA_JPA_TEST_CONFIG)
                .build();
        }
        return AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
            .addMember(ANNOTATION_VALUE, "{$T.class, $T.class}", SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG,
                SpringTestClassNames.ERROR_RESPONSE_AUTO_CONFIG)
            .build();
    }

    /**
     * Keeps the real datasource for the slice. {@code @DataJpaTest} replaces
     * the datasource with an embedded database by default, which would ignore
     * the imported Postgres container and run against H2 — hiding any
     * Postgres-only mapping (a {@code tsvector} generated column, an
     * inheritance discriminator check) behind a dialect that does not enforce
     * it. {@code Replace.NONE} makes the container the slice actually imports
     * the one it runs against.
     *
     * @return the {@code @AutoConfigureTestDatabase(replace = NONE)} annotation.
     */
    private static AnnotationSpec testDatabaseAnnotation() {

        return AnnotationSpec.builder(SpringTestClassNames.AUTO_CONFIGURE_TEST_DATABASE)
            .addMember("replace", "$T.NONE", SpringTestClassNames.TEST_DATABASE_REPLACE)
            .build();
    }

    // The slice runs each test in a transaction begun before any @BeforeEach, and beginning it opens the Hibernate
    // session, which refuses to open with no tenant bound: the tenant is bound before the transaction instead.
    private static void addTenancyLifecycle(final TypeSpec.Builder typeBuilder, final boolean tenantScoped) {

        if (!tenantScoped) {

            return;
        }
        typeBuilder.addMethod(MethodSpec.methodBuilder("bindTestTenant")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringTestClassNames.BEFORE_TX)
            .addStatement("$N.set($S)", TENANT_CONTEXT_FIELD, TenantTestBinding.TEST_TENANT)
            .build());
        typeBuilder.addMethod(MethodSpec.methodBuilder("clearTestTenant")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringTestClassNames.AFTER_TX)
            .addStatement("$N.clear()", TENANT_CONTEXT_FIELD)
            .build());
    }

    private static List<TypeName> parameterise(
        final List<ClassName> interfaces, final TypeName idType, final ClassName entityType) {

        final List<TypeName> result = new ArrayList<>(interfaces.size());

        for (final ClassName iface: interfaces) {

            result.add(ParameterizedTypeName.get(iface, idType, entityType));
        }
        return result;
    }

    // The controller flags say whether a transport exposes the save; the repository saves for an internal save too.
    private static
        ControllerSurfaceFlags withRepositorySave(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final ControllerSurfaceFlags.Writes writes = flags.writes();
        return new ControllerSurfaceFlags(flags.reads(), flags.queries(),
            new ControllerSurfaceFlags.Writes(metadata.operations().hasSave(), writes.hasUpdateById(),
                writes.hasPatchById(), writes.hasDeleteById(), writes.hasAction()),
            flags.bulk(), flags.contract(), flags.behaviour(), flags.classpath());
    }

    private static List<ClassName> collectInterfaces(
        final ControllerSurfaceFlags flags, @Nullable final CompositeKeyTestInfo compositeKey) {

        final List<ClassName> interfaces = new ArrayList<>();
        addIf(interfaces, flags.reads().hasFindById(), SpringTestClassNames.REPOSITORY_FIND_BY_ID_TEST);
        addIf(interfaces, flags.reads().hasExistsById(), SpringTestClassNames.REPOSITORY_EXISTS_BY_ID_TEST);
        // The generated-id save contract (RepositorySaveTest) asserts the persistence layer assigns the id on save —
        // it cannot hold for a composite @EmbeddedId, which the caller always supplies. The supplied-id save path is
        // instead proven end-to-end by the generated functional test's POST.
        addIf(interfaces, flags.writes().hasSave() && compositeKey == null, SpringTestClassNames.REPOSITORY_SAVE_TEST);
        addIf(interfaces, flags.writes().hasUpdateById(), SpringTestClassNames.REPOSITORY_UPDATE_BY_ID_TEST);
        addIf(interfaces, flags.writes().hasDeleteById(), SpringTestClassNames.REPOSITORY_DELETE_BY_ID_TEST);
        return interfaces;
    }

    private static void addBaseMethods(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ClassName builderType,
        final TypeName idType, final ClassName entityType, @Nullable final CompositeKeyTestInfo compositeKey) {

        typeBuilder.addMethod(createEntityMethod(metadata, builderType, entityType));
        typeBuilder.addMethod(MethodSpec.methodBuilder("persistEntity")
            .addModifiers(Modifier.PUBLIC)
            .returns(entityType)
            .addParameter(entityType, "entity", Modifier.FINAL)
            .addStatement("return $N.persistAndFlush(entity)", ENTITY_MANAGER_FIELD)
            .build());
        typeBuilder.addMethod(getNonExistentIdMethod(idType, compositeKey));
    }

    private static MethodSpec createEntityMethod(
        final EntityMetadata metadata, final ClassName builderType, final ClassName entityType) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("createEntity").addModifiers(Modifier.PUBLIC).returns(entityType);

        if (RequiredParents.apply(metadata)) {

            return method
                .addStatement("return $T.withStoredParents($N.getEntityManager().getEntityManagerFactory(), $T.a$L())",
                    builderType, ENTITY_MANAGER_FIELD, builderType, metadata.entitySimpleName())
                .build();
        }
        return method.addStatement("return $T.a$L()", builderType, metadata.entitySimpleName()).build();
    }

    private static
        MethodSpec getNonExistentIdMethod(final TypeName idType, @Nullable final CompositeKeyTestInfo compositeKey) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("getNonExistentId").addModifiers(Modifier.PUBLIC).returns(idType);

        if (compositeKey == null) {

            return method
                .addStatement("return $T.fromString($S)", ClassName.get("java.util", "UUID"),
                    "00000000-0000-0000-0000-000000000000")
                .build();
        }
        return method.addStatement("return $L", CompositeKeyTestSupport.absentIdExpression(compositeKey)).build();
    }

    // @Autowired on the constructor is what makes it autowirable: Spring then resolves every argument
    // and no JUnit ParameterResolver competes for one. The @Qualifier pins the repository to its Spring
    // Data bean name, which is load-bearing rather than cosmetic — an application may register further
    // repositories extending the generated one, leaving several beans assignable to the same type and a
    // by-type injection ambiguous.
    private static void addInjectedState(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ClassName entityType,
        final boolean cqrs, final boolean tenantScoped) {

        final List<ParameterSpec> parameters = new ArrayList<>();

        if (cqrs) {

            parameters.add(repositoryParameter(entityType, metadata.entitySimpleName() + "ReadRepository", READ_FIELD));
            parameters
                .add(repositoryParameter(entityType, metadata.entitySimpleName() + "WriteRepository", WRITE_FIELD));
        } else {

            parameters.add(repositoryParameter(entityType, metadata.entitySimpleName() + "Repository", UNIFIED_FIELD));
        }
        parameters.add(parameter(SpringTestClassNames.TEST_ENTITY_MANAGER, ENTITY_MANAGER_FIELD));

        if (tenantScoped) {

            parameters.add(parameter(SpringTestClassNames.TENANT_CONTEXT, TENANT_CONTEXT_FIELD));
        }
        final MethodSpec.Builder constructor
            = MethodSpec.constructorBuilder().addAnnotation(SpringTestClassNames.AUTOWIRED).addParameters(parameters);

        for (final ParameterSpec parameter: parameters) {

            typeBuilder
                .addField(FieldSpec.builder(parameter.type, parameter.name, Modifier.PRIVATE, Modifier.FINAL).build());
            constructor.addStatement("this.$N = $N", parameter.name, parameter.name);
        }
        typeBuilder.addMethod(constructor.build());
    }

    private static ParameterSpec repositoryParameter(
        final ClassName entityType, final String repositorySimpleName, final String name) {

        return ParameterSpec
            .builder(ClassName.get(entityType.packageName(), repositorySimpleName), name, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.QUALIFIER)
                .addMember(ANNOTATION_VALUE, "$S", beanName(repositorySimpleName))
                .build())
            .build();
    }

    private static ParameterSpec parameter(final ClassName type, final String name) {

        return ParameterSpec.builder(type, name, Modifier.FINAL).build();
    }

    // Mirrors the bean name Spring Data derives from a repository interface.
    private static String beanName(final String repositorySimpleName) {

        return Character.toLowerCase(repositorySimpleName.charAt(0)) + repositorySimpleName.substring(1);
    }

    private static void addRepositoryGetters(
        final TypeSpec.Builder typeBuilder, final ControllerSurfaceFlags flags, final TypeName idType,
        final ClassName entityType, final boolean cqrs) {

        String readField = UNIFIED_FIELD;
        String writeField = UNIFIED_FIELD;

        if (cqrs) {

            readField = READ_FIELD;
            writeField = WRITE_FIELD;
        }
        addGetterIf(typeBuilder, flags.reads().hasFindById(), "getRepositoryFindById",
            SpringTestClassNames.REPOSITORY_FIND_BY_ID, idType, entityType, readField);
        addGetterIf(typeBuilder, flags.reads().hasExistsById(), "getRepositoryExistsById",
            SpringTestClassNames.REPOSITORY_EXISTS_BY_ID, idType, entityType, readField);
        addGetterIf(typeBuilder, flags.writes().hasSave() || flags.writes().hasUpdateById(), "getRepositorySave",
            SpringTestClassNames.REPOSITORY_SAVE, idType, entityType, writeField);
        addGetterIf(typeBuilder, flags.writes().hasDeleteById(), "getRepositoryDeleteById",
            SpringTestClassNames.REPOSITORY_DELETE_BY_ID, idType, entityType, writeField);
    }

    private static void addGetterIf(
        final TypeSpec.Builder typeBuilder, final boolean condition, final String methodName, final ClassName portType,
        final TypeName idType, final ClassName entityType, final String fieldName) {

        if (!condition) {

            return;
        }
        typeBuilder.addMethod(MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(portType, idType, entityType))
            .addStatement("return $N", fieldName)
            .build());
    }

    private static void addWritableMethods(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final ClassName entityType, @Nullable final CompositeKeyTestInfo compositeKey) {

        if (!flags.writes().hasSave() && !flags.writes().hasUpdateById() && !flags.writes().hasDeleteById()) {

            return;
        }
        typeBuilder.addMethod(MethodSpec.methodBuilder("getEntityManager")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.ENTITY_MANAGER)
            .addStatement("return $N.getEntityManager()", ENTITY_MANAGER_FIELD)
            .build());
        typeBuilder.addMethod(MethodSpec.methodBuilder("getEntityClass")
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Class.class), entityType))
            .addStatement("return $T.class", entityType)
            .build());

        if (flags.writes().hasSave() && compositeKey == null) {

            typeBuilder.addMethod(MethodSpec.methodBuilder("createEntityWithoutId")
                .addModifiers(Modifier.PUBLIC)
                .returns(entityType)
                .addStatement("return createEntity()")
                .build());
        }

        if (flags.writes().hasUpdateById()) {

            typeBuilder.addMethod(mutateEntityMethod(metadata, entityType));
            typeBuilder.addMethod(buildStaleEntityMethod(metadata, entityType));
        }
    }

    private static MethodSpec mutateEntityMethod(final EntityMetadata metadata, final ClassName entityType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("mutateEntity")
            .addModifiers(Modifier.PUBLIC)
            .returns(entityType)
            .addParameter(entityType, MANAGED_PARAM, Modifier.FINAL);
        final String mutableField = EmitterFields.firstMutableStringField(metadata);

        if (mutableField == null) {

            method.addStatement("return managed");
        } else {

            method.addStatement("return managed.toBuilder().$N($S).build()", mutableField, "Mutated value");
        }
        return method.build();
    }

    private static MethodSpec buildStaleEntityMethod(final EntityMetadata metadata, final ClassName entityType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("buildStaleEntity")
            .addModifiers(Modifier.PUBLIC)
            .returns(entityType)
            .addAnnotation(SpringTestClassNames.NULLABLE)
            .addParameter(entityType, MANAGED_PARAM, Modifier.FINAL);

        if (metadata.versioned()) {

            method.addStatement("return managed.toBuilder().version($L).build()", "managed.getVersion() - 1");
        } else {

            method.addStatement("return null");
        }
        return method.build();
    }

    private static void addIf(final List<ClassName> sink, final boolean condition, final ClassName candidate) {

        if (condition) {

            sink.add(candidate);
        }
    }
}
