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
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.CliDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the command line subcommand and the message consumer that create a
 * parent together with its children.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenCommandEmissionTest {

    /** The package the fixture types live in. */
    private static final String PACKAGE = "com.example";

    /** The package of the boundary types. */
    private static final String DTO_PACKAGE = PACKAGE + ".dto";

    /** The parent's collection. */
    private static final String COMPANIES = "companies";

    /** The child's field naming its parent. */
    private static final String DEPARTMENT_FIELD = "department";

    /** The processor name. */
    private static final String PROCESSOR = "test.Processor";

    /** The parent record. */
    private static final ClassName DEPARTMENT = ClassName.get(PACKAGE, "Department");

    /** The parent's persistence entity. */
    private static final ClassName DEPARTMENT_ENTITY = ClassName.get(PACKAGE, "DepartmentEntity");

    /** The type the child's model holds its parent as. */
    private static final ClassName DEPARTMENT_MODEL = ClassName.get(PACKAGE, "DepartmentModel");

    /** The child's simple name. */
    private static final String COMPANY_NAME = "Company";

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The child's domain type. */
    private static final ClassName COMPANY = ClassName.get(PACKAGE, COMPANY_NAME);

    /** The parent's boundary types. */
    private static final DtoTypology DEPARTMENT_TYPOLOGY
        = DtoTypology.split(ClassName.get(DTO_PACKAGE, "DepartmentRequest"),
            ClassName.get(DTO_PACKAGE, "DepartmentResponse"), null, DEPARTMENT_MODEL,
            ClassName.get(DTO_PACKAGE, "DepartmentDtoMapper"), ClassName.get(DTO_PACKAGE, "DepartmentEntityMapper"));

    @Test
    void shouldAddCreateSubcommandToTheChildGroupWhenItCarriesTheCommandLine() {

        final String code
            = new CliCommandConfigGenerator(child(plan(true, false), false), PROCESSOR).generate().toString();

        assertThat(code).contains("class CompanyCli")
            .contains("CreateDepartmentWithCompanies.class")
            .contains("name = \"create-department-with-companies\"")
            .contains("CliChildrenCreationDispatcher<DepartmentWithCompaniesCommand, DepartmentModel, Company>")
            .contains("new CliChildrenCreationDispatcher<>(serializer, DepartmentWithCompaniesCommand.class, "
                + "service::create")
            .contains("dispatcher.onCreate(body, tenant)")
            .contains("DepartmentWithCompaniesService service");
    }

    @Test
    void shouldCheckTheParentAndEveryChildWhenCreatingFromTheCommandLine() {

        final String code
            = new CliCommandConfigGenerator(child(plan(true, false), false), PROCESSOR).generate().toString();

        assertThat(code).contains("commandValidators.getIfAvailable(CommandValidator::none).<DepartmentModel>checking(")
            .contains("commandValidators.getIfAvailable(CommandValidator::none).<Company>checking(");
    }

    @Test
    void shouldAddCreateConsumerToTheChildConfigurationWhenItCarriesMessaging() {

        final String code
            = new MessageConsumerConfigGenerator(child(plan(false, true), false), BulkConfig.disabled(), PROCESSOR)
                .generate()
                .toString();

        assertThat(code).contains("public Consumer<Message<EventMessage>> departmentWithCompaniesCreate(")
            .contains("DepartmentWithCompaniesService useCase")
            .contains("new MessageChildrenCreationDispatcher<>(mapper, DepartmentWithCompaniesCommand.class, "
                + "useCase::create")
            .contains(").createConsumer()");
    }

    @Test
    void shouldAddNoCommandWhenTheChildCarriesNeitherTheCommandLineNorMessaging() {

        final ChildrenCreationCoordinator coordinator
            = new ChildrenCreationCoordinator(child(plan(false, false), false), PROCESSOR, note -> {});

        assertThat(coordinator.cliCreations()).isEmpty();
        assertThat(coordinator.messagingCreations()).isEmpty();
    }

    @Test
    void shouldAddNoCommandAndSayWhyWhenTheParentRestrictsFieldWrites() {

        final List<String> notes = new ArrayList<>();
        final ChildrenCreationCoordinator coordinator
            = new ChildrenCreationCoordinator(child(plan(true, true), true), PROCESSOR, notes::add);

        assertThat(coordinator.cliCreations()).isEmpty();
        assertThat(coordinator.messagingCreations()).isEmpty();
        final List<JavaFile> files = new ArrayList<>();
        coordinator.appendTo(files);
        assertThat(files).hasSize(2);
        assertThat(notes).singleElement()
            .asString()
            .contains("Department.companies")
            .contains("serves over REST but not as a command")
            .contains("restricts the writing of a field");
    }

    @Test
    void shouldRenderTheCommandAsParentWithChildrenWhenWritingTheRecords() {

        final ChildrenCreationCoordinator coordinator
            = new ChildrenCreationCoordinator(child(plan(true, true), false), PROCESSOR, note -> {});
        final String source = coordinator.cliCreations().getFirst().commandSource();

        assertThat(source).contains("package com.example;")
            .contains("public record DepartmentWithCompaniesCommand(DepartmentModel department, List<Company> "
                + "companies) implements ParentWithChildren<DepartmentModel, Company>")
            .contains("companies = companies == null ? null : List.copyOf(companies);")
            .contains("public DepartmentModel parent()")
            .contains("return department;")
            .contains("public List<Company> children()")
            .contains("return companies;");
    }

    private static AdapterPlan plan(final boolean cli, final boolean messaging) {

        final Set<InputAdapterKind> inputs = EnumSet.of(InputAdapterKind.REST);

        if (cli) {

            inputs.add(InputAdapterKind.CLI);
        }

        if (messaging) {

            inputs.add(InputAdapterKind.MESSAGING);
        }
        return new AdapterPlan(inputs, EnumSet.of(OutputAdapterKind.JPA), EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null, null, new CliDirective("", EnumSet.noneOf(CrudOperation.class)),
            null, null, null, null, null);
    }

    private static EntityMetadata child(final AdapterPlan plan, final boolean parentRestricted) {

        final ChildrenCreation creation
            = new ChildrenCreation(COMPANIES, DEPARTMENT_TYPOLOGY, DEPARTMENT, DEPARTMENT_ENTITY, parentRestricted);
        final RelationshipDescriptor toParent = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, DEPARTMENT_ENTITY, DEPARTMENT, null,
                DEPARTMENT_MODEL, new InverseReads(COMPANIES, false, false, creation, "")),
            new RelationshipMapping(false, "", DEPARTMENT_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final PropertyDescriptor department = new PropertyDescriptor(DEPARTMENT_FIELD, DEPARTMENT_MODEL,
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, toParent);
        final DtoTypology typology = DtoTypology.split(ClassName.get(DTO_PACKAGE, "CompanyRequest"),
            ClassName.get(DTO_PACKAGE, "CompanyResponse"), null, COMPANY,
            ClassName.get(DTO_PACKAGE, "CompanyDtoMapper"), ClassName.get(DTO_PACKAGE, "CompanyEntityMapper"));

        return EntityMetadata.builder()
            .naming(PACKAGE, COMPANY_NAME, COMPANY, ClassName.get(PACKAGE, "CompanyEntity"), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .propertyCatalog(List.of(department), List.of())
            .build();
    }
}
