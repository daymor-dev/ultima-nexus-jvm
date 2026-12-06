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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the use case, controller and records generated for a parent created
 * together with its children.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenCreationGeneratorTest {

    /** The ordering property of the fixtures. */
    private static final String POSITION = "position";

    /** The role writing the fixtures. */
    private static final String TASK_WRITER = "TASK_WRITER";

    /** The role reading the fixtures. */
    private static final String USER_ROLE = "USER";

    /** The use case method authorizing a child. */
    private static final String AUTHORIZE_CHILD = "authorizeChild";

    /** The package the fixture types live in. */
    private static final String PACKAGE = "com.example";

    /** The package of the boundary types. */
    private static final String DTO_PACKAGE = PACKAGE + ".dto";

    /** The parent's collection. */
    private static final String COMPANIES = "companies";

    /** The child's field naming its parent. */
    private static final String DEPARTMENT_FIELD = "department";

    /** The parent record, which the child's fixture metadata calls {@code Department}. */
    private static final ClassName DEPARTMENT = ClassName.get(PACKAGE, "Department");

    /** The parent's persistence entity. */
    private static final ClassName DEPARTMENT_ENTITY = ClassName.get(PACKAGE, "DepartmentEntity");

    /** The type the child's model holds its parent as. */
    private static final ClassName DEPARTMENT_MODEL = ClassName.get(PACKAGE, "DepartmentModel");

    /** The parent's boundary types. */
    private static final DtoTypology DEPARTMENT_TYPOLOGY
        = DtoTypology.split(ClassName.get(DTO_PACKAGE, "DepartmentRequest"),
            ClassName.get(DTO_PACKAGE, "DepartmentResponse"), null, DEPARTMENT_MODEL,
            ClassName.get(DTO_PACKAGE, "DepartmentDtoMapper"), ClassName.get(DTO_PACKAGE, "DepartmentEntityMapper"));

    /** What the parent declared on its collection of {@code Company} rows. */
    private static final ChildrenCreation CREATION
        = new ChildrenCreation(COMPANIES, DEPARTMENT_TYPOLOGY, DEPARTMENT, DEPARTMENT_ENTITY);

    @Test
    void shouldStoreTheParentThenEveryChildInOneTransactionWhenGeneratingTheUseCase() {

        final String source = generator().service().toString();

        assertThat(source).contains("@Service")
            .contains("@Transactional")
            .contains("public class DepartmentWithCompaniesService")
            .contains("CreatedWithChildren<DepartmentModel, Company> create(")
            .contains("final DepartmentModel stored = departmentService.save(parent)")
            .contains("final DepartmentModel parentRef = DepartmentModel.builder().id(stored.getId()).build()")
            .contains("companyService.save(child.toBuilder().department(parentRef).build())");
    }

    @Test
    void shouldBindTheRequestUnderTheParentsPathWhenGeneratingTheController() {

        final String source = generator().controller().toString();

        assertThat(source).contains("@RequestMapping(\"/departments\")")
            .contains("@PostMapping(\"/with-companies\")")
            .contains("@Validated({Default.class, RequiredOnCreate.class}) @RequestBody final "
                + "DepartmentWithCompaniesRequest body")
            .contains("final CompanyRequest")
            .contains("MvcUriComponentsBuilder.fromController(DepartmentController.class)")
            .contains("ResponseEntity.created(location).body(response)");
    }

    @Test
    void shouldRefuseChildNamingItsParentWhenGeneratingTheController() {

        final String source = generator().controller().toString();

        assertThat(source).contains("if (request.department() != null)").contains("must not name a department");
    }

    @Test
    void shouldValidateTheParentAndEveryChildWhenRenderingTheRequest() {

        final String source = generator().records().requestSource();

        assertThat(source).contains("package com.example.dto;")
            .contains("public record DepartmentWithCompaniesRequest(")
            .contains("@NotNull @Valid DepartmentRequest department")
            .contains("@NotNull @Valid List<CompanyRequest> companies")
            .contains("companies = companies == null ? null : List.copyOf(companies);");
    }

    @Test
    void shouldCarryTheParentAndTheChildrenWhenRenderingTheResponse() {

        final String source = generator().records().responseSource();

        assertThat(source).contains("public record DepartmentWithCompaniesResponse(")
            .contains("DepartmentResponse department")
            .contains("List<CompanyResponse> companies")
            .doesNotContain("@Valid");
    }

    @Test
    void shouldRequireTheChildsWriteRolesWhenTheChildIsSecured() {

        final String source = generator(secured(List.of(TASK_WRITER, "EDITOR"))).controller().toString();

        assertThat(source).contains("@PreAuthorize(\"hasAnyRole('TASK_WRITER', 'EDITOR')\")");
    }

    @Test
    void shouldRequireAuthenticationWhenTheChildIsSecuredWithoutWriteRoles() {

        final String source = generator(secured(List.of())).controller().toString();

        assertThat(source).contains("@PreAuthorize(\"isAuthenticated()\")");
    }

    @Test
    void shouldAddNoAuthorizationWhenTheChildIsNotSecured() {

        final String source = generator().controller().toString();

        assertThat(source).doesNotContain("PreAuthorize");
    }

    @Test
    void shouldCheckTheChildsSaveExpressionOnEveryChildWhenTheChildDeclaresOne() {

        final SecurityConfig security = withSaveExpression("#body.name != 'Locked'");

        final String service = generator(security).service().toString();
        final String controller = generator(security).controller().toString();

        assertThat(service).contains("@PreAuthorize(\"#body.name != 'Locked'\")")
            .contains("public void " + AUTHORIZE_CHILD + "(final CompanyRequest body)");
        assertThat(controller).contains("body.companies().forEach(departmentWithCompaniesService::authorizeChild)");
    }

    @Test
    void shouldCheckNoChildExpressionWhenTheChildDeclaresNone() {

        final SecurityConfig security = secured(List.of(TASK_WRITER));

        assertThat(generator(security).service().toString()).doesNotContain(AUTHORIZE_CHILD);
        assertThat(generator(security).controller().toString()).doesNotContain(AUTHORIZE_CHILD);
    }

    @Test
    void shouldStoreEachChildWithItsIndexWhenTheParentOrdersItsChildren() {

        final String source = generator(SecurityConfig.disabled(), POSITION, TypeName.INT.box()).service().toString();

        assertThat(source).contains("for (int index = 0; index < children.size(); index++)")
            .contains("children.get(index).toBuilder().position(index).department(parentRef).build()");
    }

    @Test
    void shouldStoreLongIndexWhenTheOrderingPropertyIsLong() {

        final String source = generator(SecurityConfig.disabled(), POSITION, TypeName.LONG).service().toString();

        assertThat(source).contains(".position((long) index)");
    }

    @Test
    void shouldKeepTheRequestOrderUntouchedWhenTheParentDeclaresNoOrder() {

        assertThat(generator().service().toString()).doesNotContain("index")
            .contains("for (final Company child: children)");
    }

    private static SecurityConfig withSaveExpression(final String save) {

        return new SecurityConfig(true, new SecurityRoleMatrix(List.of(USER_ROLE), List.of("W"), List.of()),
            new SecurityPreAuthConfig("", "", save, "", "", ""), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(),
            Map.of());
    }

    private static SecurityConfig secured(final List<String> writeRoles) {

        return new SecurityConfig(true, new SecurityRoleMatrix(List.of(USER_ROLE), writeRoles, List.of()),
            SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
    }

    private static ChildrenCreationGenerator generator() {

        return generator(SecurityConfig.disabled());
    }

    private static ChildrenCreationGenerator generator(final SecurityConfig security) {

        return generator(security, "", TypeName.INT);
    }

    private static ChildrenCreationGenerator generator(
        final SecurityConfig security, final String orderBy, final TypeName orderType) {

        final RelationshipDescriptor toParent = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, DEPARTMENT_ENTITY, DEPARTMENT, null,
                DEPARTMENT_MODEL, new InverseReads(COMPANIES, false, false, CREATION, orderBy)),
            new RelationshipMapping(false, "", DEPARTMENT_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final PropertyDescriptor department
            = new PropertyDescriptor(DEPARTMENT_FIELD, DEPARTMENT, List.of(), false, false, false, toParent);
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
        final PropertyDescriptor position
            = new PropertyDescriptor(POSITION, orderType, List.of(), false, false, false, null);
        final EntityMetadata child = childMetadata(List.of(department, position), context);
        final TypeName parentReference = DEPARTMENT_MODEL;

        return new ChildrenCreationGenerator(child, toParent, GeneratorTestHelper.PROCESSOR_NAME, parentReference);
    }

    private static EntityMetadata childMetadata(final List<PropertyDescriptor> properties, final DtoContext context) {

        final ClassName domain = ClassName.get(PACKAGE, GeneratorTestHelper.ENTITY_NAME);
        final DtoTypology typology = DtoTypology.split(ClassName.get(DTO_PACKAGE, "CompanyRequest"),
            ClassName.get(DTO_PACKAGE, "CompanyResponse"), null, domain, ClassName.get(DTO_PACKAGE, "CompanyDtoMapper"),
            ClassName.get(DTO_PACKAGE, "CompanyEntityMapper"));

        return EntityMetadata.builder()
            .naming(PACKAGE, GeneratorTestHelper.ENTITY_NAME, domain,
                ClassName.get(PACKAGE, GeneratorTestHelper.ENTITY_CLASS_NAME), typology)
            .idTypeInfo(GeneratorTestHelper.UUID_TYPE, GeneratorTestHelper.UUID_TYPE)
            .api(CrudOperationSet.all(), GeneratorTestHelper.REST_PATH)
            .persistence(GeneratorTestHelper.TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .dtoContext(context)
            .propertyCatalog(properties, List.of())
            .build();
    }
}
