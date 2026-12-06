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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

/**
 * Generates a {@code @Component}-annotated
 * {@code EntitySecurityContribution} bean for an entity whose
 * resolved {@code SecurityConfig} carries a non-disabled
 * {@code @Secured} annotation.
 *
 * <p>
 * The generated bean exposes the entity's HTTP base path + the
 * resolved role matrix to the runtime
 * {@code SecurityFilterChainAutoConfig}, which collects every
 * contribution and translates them into
 * {@code AuthorizeHttpRequestsConfigurer.requestMatchers(...)}
 * rules. The result is HTTP-layer authorisation: the role-matrix
 * decision runs in the security filter chain before Spring MVC
 * parses the request body, so an unauthorised request to a write
 * endpoint receives {@code 403} regardless of body validity. This
 * is Spring 6's documented best practice for HTTP-route
 * authorisation and a strict improvement over the prior
 * method-level {@code @PreAuthorize} weave (which ran auth at
 * method-invocation time, after argument binding + validation).
 * </p>
 *
 * <p>
 * Per-operation custom SpEL ({@code @PreAuth(save = "...")}) is
 * orthogonal — it stays a method-level annotation woven onto the
 * controller handler. The two mechanisms compose at runtime: the
 * filter chain enforces the role matrix first, then any
 * {@code @PreAuthorize} from {@code @PreAuth} runs at method
 * invocation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EntitySecurityContributionGenerator {

    /** SPI interface simple name + generated class name suffix. */
    private static final String CONTRIBUTION_SIMPLE_NAME = "EntitySecurityContribution";

    /** Security-contract package shared by the SPI types. */
    private static final String SECURITY_CONTRACT_PKG = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** Spring's {@code @Component} stereotype. */
    private static final ClassName COMPONENT = ClassName.get("org.springframework.stereotype", "Component");

    /** Runtime SPI marker. */
    private static final ClassName CONTRIBUTION = ClassName.get(SECURITY_CONTRACT_PKG, CONTRIBUTION_SIMPLE_NAME);

    /** Runtime rules record. */
    private static final ClassName RULES = ClassName.get(SECURITY_CONTRACT_PKG, "SecurityContributionRules");

    /** {@code java.util.List} referenced by the emitted role-list literals. */
    private static final ClassName LIST = ClassName.get("java.util", "List");

    private EntitySecurityContributionGenerator() {

        // Not instantiable
    }

    /**
     * Builds the contribution {@link JavaFile} for the entity.
     *
     * @param  packageName      the package the generated bean lives in.
     * @param  entitySimpleName the entity's simple name (used in the
     *                          generated class name + the
     *                          {@code entityName()} accessor).
     * @param  basePath         the HTTP base path of the generated
     *                          controller (the {@code @RequestMapping}
     *                          value).
     * @param  security         the resolved security configuration
     *                          for the entity.
     * @param  processorName    the fully qualified name of the
     *                          invoking processor, embedded in
     *                          {@code @Generated}.
     * @return                  the generated {@link JavaFile}.
     */
    static JavaFile generate(
        final String packageName, final String entitySimpleName, final String basePath, final SecurityConfig security,
        final String processorName) {

        final SecurityRoleMatrix matrix = security.roleMatrix();
        return contributionFile(packageName, entitySimpleName + CONTRIBUTION_SIMPLE_NAME, entitySimpleName, basePath,
            new SecurityRoleMatrix(matrix.readRoles(), matrix.writeRoles(), matrix.effectiveDeleteRoles()),
            processorName);
    }

    /**
     * Generates the contribution guarding a link to an owned type.
     *
     * <p>
     * Linking or unlinking one of the target's rows changes how that row is used,
     * so it takes the target's write roles rather than the owner's: a listener may
     * tag a track with their own tag although only an administrator edits tracks.
     * Which of the target's rows the caller may link is then decided by its
     * ownership, below the path rule. Reads stay the owner's, since the listing is
     * served under the owner's path.
     * </p>
     *
     * @param  packageName   the owner's package.
     * @param  className     the contribution's simple name.
     * @param  entityName    the name the contribution reports.
     * @param  linkPath      the link surface's path pattern.
     * @param  ownerRoles    the owner's role matrix.
     * @param  targetWrite   the target's write roles.
     * @param  processorName the generating processor's name.
     * @return               the generated file.
     */
    static JavaFile generateLink(
        final String packageName, final String className, final String entityName, final String linkPath,
        final SecurityRoleMatrix ownerRoles, final List<String> targetWrite, final String processorName) {

        return contributionFile(packageName, className, entityName, linkPath,
            new SecurityRoleMatrix(ownerRoles.readRoles(), targetWrite, targetWrite), processorName);
    }

    /**
     * Generates the contribution guarding an entity's audit-trail routes with the roles
     * {@code @History(readRoles = ...)} names.
     *
     * <p>
     * The trail is read at {@code {basePath}/{id}/history}, below the entity's own path, and the filter chain
     * matches the deepest path first, so this rule wins over the entity's read roles for that sub-tree only.
     * The trail has no write route; the entity's write and delete roles are carried over so a verb the route
     * does not serve is refused as it is on the entity.
     * </p>
     *
     * @param  packageName      the entity's package.
     * @param  entitySimpleName the entity's simple name.
     * @param  basePath         the entity's REST base path.
     * @param  security         the entity's resolved security configuration.
     * @param  historyReadRoles the roles that may read the trail.
     * @param  processorName    the generating processor's name.
     * @return                  the generated file.
     */
    static JavaFile generateHistory(
        final String packageName, final String entitySimpleName, final String basePath, final SecurityConfig security,
        final List<String> historyReadRoles, final String processorName) {

        final SecurityRoleMatrix matrix = security.roleMatrix();
        return contributionFile(packageName, entitySimpleName + "HistorySecurityContribution",
            entitySimpleName + ".history", basePath + "/*/history",
            new SecurityRoleMatrix(historyReadRoles, matrix.writeRoles(), matrix.effectiveDeleteRoles()),
            processorName);
    }

    /**
     * Generates the contribution guarding the route that restores an entity to a recorded revision.
     *
     * <p>
     * Restoring writes the entity and puts back values read from its trail, so the caller needs both: one of the
     * entity's write roles and one of the roles that may read the trail. The route sits below the trail path, and the
     * filter chain matches the deepest path first, so this rule wins for it alone. When the trail is open to any
     * signed-in caller there is no second list to demand.
     * </p>
     *
     * {@snippet :
     *
     * JavaFile file = EntitySecurityContributionGenerator.generateHistoryRestore("com.acme", "Order", "/orders",
     *     security, List.of("AUDITOR"), "StackProcessor");
     * }
     *
     * @param  packageName      the entity's package.
     * @param  entitySimpleName the entity's simple name.
     * @param  basePath         the entity's REST base path.
     * @param  security         the entity's resolved security configuration.
     * @param  trailReadRoles   the roles that may read the trail: the history's own, or the entity's read roles.
     * @param  processorName    the generating processor's name.
     * @return                  the generated file.
     */
    static JavaFile generateHistoryRestore(
        final String packageName, final String entitySimpleName, final String basePath, final SecurityConfig security,
        final List<String> trailReadRoles, final String processorName) {

        final SecurityRoleMatrix matrix = security.roleMatrix();
        final TypeSpec.Builder type = contributionType(entitySimpleName + "HistoryRestoreSecurityContribution",
            entitySimpleName + ".history.restore", basePath + "/*/history/*/restore",
            new SecurityRoleMatrix(trailReadRoles, matrix.writeRoles(), matrix.effectiveDeleteRoles()), processorName);

        if (!trailReadRoles.isEmpty()) {

            type.addMethod(MethodSpec.methodBuilder("writeAlsoRequires")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(LIST, ClassName.get(String.class)))
                .addStatement("return $L", roleListLiteral(trailReadRoles))
                .build());
        }
        return JavaFile.builder(packageName, type.build()).skipJavaLangImports(true).build();
    }

    private static JavaFile contributionFile(
        final String packageName, final String className, final String entityName, final String basePath,
        final SecurityRoleMatrix roles, final String processorName) {

        return JavaFile
            .builder(packageName, contributionType(className, entityName, basePath, roles, processorName).build())
            .skipJavaLangImports(true)
            .build();
    }

    private static TypeSpec.Builder contributionType(
        final String className, final String entityName, final String basePath, final SecurityRoleMatrix roles,
        final String processorName) {

        return TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(CONTRIBUTION)
            .addMethod(stringAccessor("entityName", entityName))
            .addMethod(stringAccessor("basePath", basePath))
            .addMethod(rulesAccessor(roles));
    }

    private static MethodSpec stringAccessor(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }

    private static MethodSpec rulesAccessor(final SecurityRoleMatrix matrix) {

        return MethodSpec.methodBuilder("rules")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(RULES)
            .addStatement("return new $T($L, $L, $L, $L)", RULES, roleListLiteral(matrix.readRoles()),
                roleListLiteral(matrix.writeRoles()), roleListLiteral(matrix.deleteRoles()), true)
            .build();
    }

    private static CodeBlock roleListLiteral(final List<String> roles) {

        if (roles.isEmpty()) {

            return CodeBlock.of("$T.of()", LIST);
        }
        final CodeBlock.Builder builder = CodeBlock.builder().add("$T.of(", LIST);
        boolean first = true;

        for (final String role: roles) {

            if (!first) {

                builder.add(", ");
            }
            builder.add("$S", role);
            first = false;
        }
        builder.add(")");
        return builder.build();
    }
}
