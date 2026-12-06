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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Subject}PrivacyController} — a
 * {@code @RestController} answering a data subject's access and erasure
 * requests by implementing the privacy controller base.
 *
 * <p>
 * Exactly one is emitted per application, on the entity marked as the data
 * subject, because a privacy request names a person rather than a row of
 * some particular table. The controller constructor-injects the neutral
 * subject-data port and an {@code ObjectProvider<TenantContext>} so a
 * multi-tenant application scopes the request while a single-tenant one
 * needs no such bean.
 * </p>
 *
 * <p>
 * The blocking and reactive forms differ only in the base they implement
 * and the port they read through, so one generator emits both rather than
 * duplicating the wiring twice.
 * </p>
 *
 * {@snippet :
 *
 * PrivacyControllerClassGenerator gen
 *     = new PrivacyControllerClassGenerator("com.example", "Customer", false, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    PrivacyStackClassNames
 * @since  0.9.0
 */
public final class PrivacyControllerClassGenerator {

    /** Suffix forming the generated privacy-controller class name. */
    private static final String SUFFIX = "PrivacyController";

    /** The subject-data-port field name. */
    private static final String PORT_FIELD = "subjectDataPort";

    /** The access-policy field name. */
    private static final String POLICY_FIELD = "accessPolicy";

    /** The tenant-context provider field name. */
    private static final String TENANT_PROVIDER_FIELD = "tenantContextProvider";

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** JavaPoet format assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** JavaPoet format returning a field. */
    private static final String RETURN_FIELD = "return $N";

    /** JavaPoet format returning a string literal. */
    private static final String RETURN_LITERAL = "return $S";

    /** The tenant a single-tenant deployment reports. */
    private static final String NO_TENANT = "";

    /** The package the generated controller is emitted into. */
    private final String packageName;

    /** The simple name of the data-subject entity. */
    private final String subjectSimpleName;

    /** Whether the reactive controller is emitted rather than the blocking one. */
    private final boolean reactive;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /** The roles admitted besides the subject themself, in declaration order. */
    private final List<String> accessRoles;

    /**
     * Creates a privacy-controller generator for the data subject.
     *
     * @param packageName       the package to emit into.
     * @param subjectSimpleName the data-subject entity's simple name.
     * @param reactive          whether to emit the reactive controller.
     * @param processorName     the canonical processor name for
     *                          {@code @Generated}.
     * @param accessRoles       the roles admitted besides the subject
     *                          themself, empty to admit only the subject.
     */
    public PrivacyControllerClassGenerator(
        final String packageName, final String subjectSimpleName, final boolean reactive, final String processorName,
        final List<String> accessRoles) {

        this.packageName = Objects.requireNonNull(packageName, "packageName");
        this.subjectSimpleName = Objects.requireNonNull(subjectSimpleName, "subjectSimpleName");
        this.reactive = reactive;
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.accessRoles = List.copyOf(new LinkedHashSet<>(Objects.requireNonNull(accessRoles, "accessRoles")));
    }

    /**
     * Generates the privacy controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ParameterizedTypeName tenantProviderType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, PrivacyStackClassNames.TENANT_CONTEXT);
        final ClassName portType = portType();

        final TypeSpec type = TypeSpec.classBuilder(subjectSimpleName + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(baseType())
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec.builder(portType, PORT_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(
                FieldSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec
                .builder(PrivacyStackClassNames.SUBJECT_ACCESS_POLICY, POLICY_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addMethod(constructor(portType, tenantProviderType))
            .addMethod(portAccessor(portType))
            .addMethod(policyAccessor())
            .addMethod(rolesAccessor())
            .addMethod(subjectType())
            .addMethod(tenant())
            .build();

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private ClassName baseType() {

        if (reactive) {

            return PrivacyStackClassNames.REACTIVE_CONTROLLER_PRIVACY;
        }
        return PrivacyStackClassNames.MVC_CONTROLLER_PRIVACY;
    }

    private ClassName portType() {

        if (reactive) {

            return PrivacyStackClassNames.REACTIVE_SUBJECT_DATA_PORT;
        }
        return PrivacyStackClassNames.SUBJECT_DATA_PORT;
    }

    private String portAccessorName() {

        if (reactive) {

            return "getReactiveSubjectDataPort";
        }
        return "getSubjectDataPort";
    }

    private MethodSpec constructor(final ClassName portType, final ParameterizedTypeName tenantProviderType) {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(portType, PORT_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(PrivacyStackClassNames.SUBJECT_ACCESS_POLICY, POLICY_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGN_FIELD, PORT_FIELD, PORT_FIELD)
            .addStatement(ASSIGN_FIELD, TENANT_PROVIDER_FIELD, TENANT_PROVIDER_FIELD)
            .addStatement(ASSIGN_FIELD, POLICY_FIELD, POLICY_FIELD)
            .build();
    }

    private MethodSpec portAccessor(final ClassName portType) {

        return MethodSpec.methodBuilder(portAccessorName())
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(portType)
            .addStatement(RETURN_FIELD, PORT_FIELD)
            .build();
    }

    private MethodSpec policyAccessor() {

        return MethodSpec.methodBuilder("getSubjectAccessPolicy")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(PrivacyStackClassNames.SUBJECT_ACCESS_POLICY)
            .addStatement(RETURN_FIELD, POLICY_FIELD)
            .build();
    }

    private MethodSpec rolesAccessor() {

        final ParameterizedTypeName rolesType
            = ParameterizedTypeName.get(ClassName.get(Set.class), ClassName.get(String.class));
        final MethodSpec.Builder method = MethodSpec.methodBuilder("getAccessRoles")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(rolesType);

        if (accessRoles.isEmpty()) {

            return method.addStatement("return $T.of()", Set.class).build();
        }
        final CodeBlock roles
            = CodeBlock.join(accessRoles.stream().map(role -> CodeBlock.of("$S", role)).toList(), ", ");
        return method.addStatement("return $T.of($L)", Set.class, roles).build();
    }

    private MethodSpec subjectType() {

        return MethodSpec.methodBuilder("getSubjectType")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ClassName.get(String.class))
            .addStatement(RETURN_LITERAL, subjectSimpleName)
            .build();
    }

    private MethodSpec tenant() {

        return MethodSpec.methodBuilder("getTenant")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ClassName.get(String.class))
            .addStatement("final $T context = $N.getIfAvailable()", PrivacyStackClassNames.TENANT_CONTEXT,
                TENANT_PROVIDER_FIELD)
            .beginControlFlow("if (context == null)")
            .addStatement(RETURN_LITERAL, NO_TENANT)
            .endControlFlow()
            .addStatement("final $T tenant = context.getCurrentTenantId()", ClassName.get(String.class))
            .beginControlFlow("if (tenant == null)")
            .addStatement(RETURN_LITERAL, NO_TENANT)
            .endControlFlow()
            .addStatement("return tenant")
            .build();
    }
}
