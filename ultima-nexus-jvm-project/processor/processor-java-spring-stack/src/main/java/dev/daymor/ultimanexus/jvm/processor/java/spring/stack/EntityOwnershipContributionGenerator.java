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
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

/**
 * Emits the {@code {Entity}EntityOwnershipContribution} bean carrying what an
 * entity declared through {@code @OwnedBy}.
 *
 * <p>
 * The declaration travels to runtime as data rather than as generated branches,
 * so one resolver and one query seam serve every owned entity on both stacks.
 * The peer of {@link EntitySecurityContributionGenerator}: that one carries
 * which role may reach the endpoint, this one carries whose rows the caller may
 * see.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = EntityOwnershipContributionGenerator.generate(packageName, "Tag", ownership, "", processorName);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipConfig
 * @since  0.9.0
 */
final class EntityOwnershipContributionGenerator {

    /** SPI interface simple name and generated class-name suffix. */
    private static final String CONTRIBUTION_SIMPLE_NAME = "EntityOwnershipContribution";

    /** Security-contract package shared by the SPI types. */
    private static final String SECURITY_CONTRACT_PKG = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** Spring's {@code @Component} stereotype. */
    private static final ClassName COMPONENT = ClassName.get("org.springframework.stereotype", "Component");

    /** Runtime SPI marker. */
    private static final ClassName CONTRIBUTION = ClassName.get(SECURITY_CONTRACT_PKG, CONTRIBUTION_SIMPLE_NAME);

    /** Runtime policy record. */
    private static final ClassName POLICY = ClassName.get(SECURITY_CONTRACT_PKG, "OwnershipPolicy");

    /** The read-grant record the policy carries. */
    private static final ClassName GRANT = POLICY.nestedClass("ReadGrant");

    /** {@code java.util.List} referenced by the emitted role-list literals. */
    private static final ClassName LIST = ClassName.get("java.util", "List");

    private EntityOwnershipContributionGenerator() {

        // Not instantiable
    }

    /**
     * Builds the contribution {@link JavaFile} for the owned entity.
     *
     * @param  packageName      the package the generated bean lives in.
     * @param  entitySimpleName the entity's simple name.
     * @param  ownership        the resolved ownership configuration.
     * @param  parentName       the simple name of the owned parent, empty when
     *                          the entity is owned directly.
     * @param  processorName    the invoking processor, embedded in
     *                          {@code @Generated}.
     * @return                  the generated {@link JavaFile}.
     */
    static JavaFile generate(
        final String packageName, final String entitySimpleName, final OwnershipConfig ownership,
        final String parentName, final String processorName) {

        return generate(packageName, entitySimpleName, ownership, parentName, processorName, "", List.of());
    }

    static JavaFile generate(
        final String packageName, final String entitySimpleName, final OwnershipConfig ownership,
        final String parentName, final String processorName, final String partyColumn,
        final List<ReadGrantResolver.Resolved> grants) {

        final TypeSpec type = TypeSpec.classBuilder(entitySimpleName + CONTRIBUTION_SIMPLE_NAME)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(CONTRIBUTION)
            .addMethod(entityNameAccessor(entitySimpleName))
            .addMethod(policyAccessor(ownership, parentName, partyColumn, grants))
            .build();

        return JavaFile.builder(packageName, type).skipJavaLangImports(true).build();
    }

    private static MethodSpec entityNameAccessor(final String entitySimpleName) {

        return MethodSpec.methodBuilder("entityName")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", entitySimpleName)
            .build();
    }

    private static MethodSpec policyAccessor(
        final OwnershipConfig ownership, final String parentName, final String partyColumn,
        final List<ReadGrantResolver.Resolved> grants) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("policy")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(POLICY);

        if (ownership.derived()) {

            return method.addStatement("return $T.throughParent($S, $S)", POLICY, ownership.through(), parentName)
                .build();
        }

        final CodeBlock.Builder policy = CodeBlock.builder()
            .add("return $T.direct($S, $S, $L, $L, $S)", POLICY, ownership.ownerProperty(), ownership.ownerPath(),
                roleListLiteral(ownership.sharedRoles()), ownership.sharedReadable(), ownership.publishedProperty());

        if (!partyColumn.isEmpty()) {

            policy.add("\n    .withParty($S, $S)", partyColumn, ownership.alsoReadableBy());
        }

        if (!grants.isEmpty()) {

            policy.add("\n    .withGrants($T.of(", LIST);
            boolean first = true;

            for (final ReadGrantResolver.Resolved grant: grants) {

                if (!first) {

                    policy.add(", ");
                }
                policy.add("new $T($S, $S, $S, $S, $L, $S, $S, $S, $L, $L)", GRANT, grant.entityType(),
                    grant.targetProperty(), grant.subjectProperty(), grant.whenProperty(),
                    roleListLiteral(grant.whenValues()), grant.issuerProperty(), grant.targetType(),
                    grant.targetOwner(), roleListLiteral(grant.previewValues()),
                    roleListLiteral(grant.previewColumns()));
                first = false;
            }
            policy.add("))");
        }
        return method.addStatement(policy.build()).build();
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

        return builder.add(")").build();
    }
}
