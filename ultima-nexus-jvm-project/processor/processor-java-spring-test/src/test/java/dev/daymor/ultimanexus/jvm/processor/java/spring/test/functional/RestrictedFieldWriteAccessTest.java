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

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the generated happy path runs as a caller authorised for every
 * write-gated {@code @RestrictedField}, while the bodies meant for a caller
 * holding none of those roles still leave such a field out.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldWriteAccessTest {

    /** The probe's package. */
    private static final String PACKAGE = "com.example";

    /** The probe's simple name. */
    private static final String SIMPLE_NAME = "Payroll";

    /** The generated functional test class the access methods are added to. */
    private static final String TEST_CLASS = "PayrollFT";

    /** The {@code @RestrictedField} member naming the roles. */
    private static final String ROLES_MEMBER = "roles";

    /** The annotation gating a field's read and write. */
    private static final ClassName RESTRICTED_FIELD
        = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "RestrictedField");

    /** A write-gated, non-null field. */
    private static final String SALARY = "salary";

    /** A read-gated only field. */
    private static final String TAX_ID = "taxId";

    /** A plain required field. */
    private static final String EMPLOYEE_NAME = "employeeName";

    /** The role the write-gated field admits. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** The role the read-gated field admits. */
    private static final String ADMIN_ROLE = "ADMIN";

    @Test
    @DisplayName("Should carry the write-gated field when building the happy-path create body")
    void shouldCarryWriteGatedFieldWhenBuildingHappyPathBody() {

        // Act
        final String body = FtRequestBodyEmitter.bodyObject(metadata(), false);

        // Assert
        assertThat(body).contains("\"" + SALARY + "\":").contains(TAX_ID).contains(EMPLOYEE_NAME);
    }

    @Test
    @DisplayName("Should leave the write-gated field out when building the unprivileged body")
    void shouldOmitWriteGatedFieldWhenBuildingUnprivilegedBody() {

        // Act
        final String body = FtRequestBodyEmitter.unprivilegedBodyObject(metadata());

        // Assert — the read-gated field admits every caller's value, so it stays.
        assertThat(body).doesNotContain(SALARY).contains(TAX_ID).contains(EMPLOYEE_NAME);
    }

    @Test
    @DisplayName("Should keep the write-gated field in the body missing the required field")
    void shouldKeepWriteGatedFieldWhenBuildingBodyWithoutRequiredField() {

        // Act
        final String body = FtRequestBodyEmitter.bodyObjectWithout(metadata(), EMPLOYEE_NAME);

        // Assert
        assertThat(body).doesNotContain(EMPLOYEE_NAME).contains(SALARY);
    }

    @Test
    @DisplayName("Should choose the write-gated field first as the one required on create")
    void shouldChooseWriteGatedFieldWhenChoosingRequiredField() {

        // Arrange — only its create-group constraint refuses it, so it is the one a regression would lose.
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(TEST_CLASS);

        // Act
        RequiredOnCreateAccessMethods.addAll(typeBuilder, metadata(), saveOnlyFlags());

        // Assert
        assertThat(methodBody(typeBuilder.build(), "getRequiredFieldName")).contains(SALARY)
            .doesNotContain(EMPLOYEE_NAME);
    }

    @Test
    @DisplayName("Should leave the write-gated field out of the body missing the required field")
    void shouldOmitWriteGatedFieldWhenItIsTheRequiredField() {

        // Arrange
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(TEST_CLASS);

        // Act
        RequiredOnCreateAccessMethods.addAll(typeBuilder, metadata(), saveOnlyFlags());

        // Assert
        assertThat(methodBody(typeBuilder.build(), "getInputJsonMissingRequiredField")).doesNotContain(SALARY)
            .contains(EMPLOYEE_NAME);
    }

    @Test
    @DisplayName("Should mint the write-gated field role for the happy-path request client")
    void shouldMintWriteGatedRoleWhenEmittingRequestClient() {

        // Arrange
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(TEST_CLASS);
        final SecurityRolesResolver.SecurityRoles roles = new SecurityRolesResolver.SecurityRoles(List.of(), List.of(),
            List.of(PAYROLL_ROLE), true, TenantResolverOption.HEADER);

        // Act
        SecuredAccessMethods.addAll(typeBuilder, metadata(), roles);

        // Assert
        assertThat(methodBody(typeBuilder.build(), "requestClient")).contains("mintForRoles(\"USER\", \"PAYROLL\")")
            .doesNotContain(ADMIN_ROLE);
    }

    private static String methodBody(final TypeSpec type, final String name) {

        return type.methodSpecs.stream()
            .filter(method -> method.name.equals(name))
            .findFirst()
            .map(MethodSpec::toString)
            .orElseThrow();
    }

    private static EntityMetadata metadata() {

        final AnnotationSpec writeGated = AnnotationSpec.builder(RESTRICTED_FIELD)
            .addMember(ROLES_MEMBER, "$S", PAYROLL_ROLE)
            .addMember("onRead", "$L", false)
            .build();
        final AnnotationSpec readGated = AnnotationSpec.builder(RESTRICTED_FIELD)
            .addMember(ROLES_MEMBER, "$S", ADMIN_ROLE)
            .addMember("onWrite", "$L", false)
            .build();
        final List<PropertyDescriptor> properties
            = List.of(property(SALARY, TypeName.get(BigDecimal.class), List.of(writeGated)),
                property(EMPLOYEE_NAME, ClassName.get(String.class), List.of()),
                property(TAX_ID, ClassName.get(String.class), List.of(readGated)));
        final TypeName idType = TypeName.get(UUID.class);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, SIMPLE_NAME + "Entity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/payrolls")
            .persistence("payroll", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }

    private static
        PropertyDescriptor property(final String name, final TypeName type, final List<AnnotationSpec> annotations) {

        return new PropertyDescriptor(name, type, annotations, false, false, false, null);
    }

    private static ControllerSurfaceFlags saveOnlyFlags() {

        return new ControllerSurfaceFlags(ControllerSurfaceFlags.Reads.NONE, ControllerSurfaceFlags.Queries.NONE,
            new ControllerSurfaceFlags.Writes(true, false, false, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
