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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OutputPortClassGenerator} verifying the
 * generated {@code @Component} output port class structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputPortClassGeneratorTest {

    /** Simple name of the generated composed port interface. */
    private static final String PORT_INTERFACE_NAME = GeneratorTestHelper.ENTITY_NAME + "OutputPort";

    /** Expected composed port-interface declaration. */
    private static final String INTERFACE_DECL = "public interface " + PORT_INTERFACE_NAME;

    /** Expected adapter (impl) class declaration. */
    private static final String CLASS_DECL
        = "public final class " + GeneratorTestHelper.ENTITY_NAME + "PersistenceAdapter";

    /** Expected {@code implements} clause naming the composed port interface. */
    private static final String IMPLEMENTS_PORT = "implements " + PORT_INTERFACE_NAME;

    /** Expected output port save fragment. */
    private static final String OUT_PORT_SAVE = "OutputPortSave<CompanyEntity>";

    /** Expected output port find-by-id fragment. */
    private static final String OUT_PORT_FIND_BY_ID = "OutputPortFindById<UUID, CompanyEntity>";

    /** Source fragment that must NOT appear in the generated output port. */
    private static final String PATCH_BY_ID_FRAGMENT = "patchById";

    private static String generate(final EntityMetadata meta) {

        final List<JavaFile> files = new OutputPortClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME).generate();
        final StringBuilder code = new StringBuilder();

        for (final JavaFile file: files) {

            code.append(file.toString());
        }
        return code.toString();
    }

    @Nested
    class AllOperationsTests {

        @Test
        void shouldGenerateOutputPortWithAllInterfaces() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert — the composed interface carries the port surface; the
            // adapter is the @Component that implements it.
            assertThat(code).contains(INTERFACE_DECL);
            assertThat(code).contains(CLASS_DECL);
            assertThat(code).contains(IMPLEMENTS_PORT);
            assertThat(code).contains("@Component");
            assertThat(code).contains("@Generated");
            assertThat(code).contains(OUT_PORT_SAVE);
            assertThat(code).contains(OUT_PORT_FIND_BY_ID);
            assertThat(code).contains("OutputPortExistsById<UUID>");
            assertThat(code).contains("OutputPortDeleteById<UUID>");
            assertThat(code).contains("OutputPortUpdateById<UUID, CompanyEntity>");
        }

        @Test
        void shouldGenerateConstructorWithRepository() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("CompanyRepository companyRepository");
            assertThat(code).contains("this.companyRepository = companyRepository");
        }

        @Test
        void shouldGenerateDelegationMethods() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("companyRepository.save(model)");
            assertThat(code).contains("companyRepository.findById(id)");
            assertThat(code).contains("companyRepository.existsById(id)");
            assertThat(code).contains("companyRepository.deleteById(id)");
        }

        @Test
        void shouldGenerateUpdateByIdWithBuilder() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("UPDATE_BY_ID"));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("b = model.toBuilder()").contains("b.id(id).build()");
        }
    }

    @Nested
    class PatchByIdTests {

        @Test
        void shouldNotDeclarePatchApplierFieldOrPatchByIdMethod() {

            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("PATCH_BY_ID"),
                List.of(GeneratorTestHelper.NAME_PROPERTY), SourceKind.RECORD);

            final String code = generate(meta);

            assertThat(code).doesNotContain("PatchApplier");
            assertThat(code).doesNotContain(PATCH_BY_ID_FRAGMENT);
            assertThat(code).contains(OUT_PORT_SAVE);
            assertThat(code).contains(OUT_PORT_FIND_BY_ID);
        }
    }

    @Nested
    class SelectiveOperationsTests {

        @Test
        void shouldOnlyIncludeSaveWhenSaveSelected() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("SAVE"));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(OUT_PORT_SAVE);
            assertThat(code).doesNotContain("OutputPortFindById");
            assertThat(code).doesNotContain(PATCH_BY_ID_FRAGMENT);
        }
    }

    @Nested
    class RelationshipDelegationTests {

        /** Relationship field name. */
        private static final String DEPT = "department";

        @Test
        void shouldNotGenerateRelationshipDelegationsWhenManyToOneFindEnabled() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all(),
                List.of(GeneratorTestHelper.manyToOneProperty(DEPT, true)), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert — M2O finder delegations are not emitted; the
            // controller composes a FilterCriterion and routes
            // through the entity's filtered findAll chain instead.
            assertThat(code).doesNotContain("findByDepartmentId");
            assertThat(code).doesNotContain("findWithRelationsByDepartmentId");
            assertThat(code).doesNotContain("countByDepartmentId");
            assertThat(code).doesNotContain("existsByDepartmentId");
        }

        @Test
        void shouldResolveTheReferenceToTheManagedRowOnEveryWrite() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all(),
                List.of(GeneratorTestHelper.manyToOneProperty(DEPT, true)), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("@PersistenceContext")
                .contains("return companyRepository.save(withReferences(model));")
                .contains("return companyRepository.save(withReferences(b.id(id)");
        }
    }

    @Nested
    class CustomDependencyTests {

        /** Custom base interface name. */
        private static final String BASE_INTERFACE = "CompanyOutputPort";

        /** Custom dependency type for an audit service. */
        private static final CustomDependency AUDIT_DEP = new CustomDependency(
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "AuditService"), "auditService", "getAuditService");

        @Test
        void shouldGenerateFieldForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(AUDIT_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("private final AuditService auditService");
        }

        @Test
        void shouldGenerateConstructorParamForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(AUDIT_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("final AuditService auditService");
            assertThat(code).contains("this.auditService = auditService");
        }

        @Test
        void shouldGenerateGetterOverrideForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(AUDIT_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("@Override");
            assertThat(code).contains("public AuditService getAuditService()");
            assertThat(code).contains("return auditService");
        }

        @Test
        void shouldReuseExistingFieldWhenNameMatches() {

            // Arrange — "companyRepository" matches the output port's existing field
            final CustomDependency dep
                = new CustomDependency(ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyRepository"),
                    "companyRepository", "getCompanyRepository");
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(dep));

            // Act
            final String code = generate(meta);

            // Assert — getter is emitted, repository field stays unique (no duplicate),
            // PatchApplier field is added because CrudOperationSet.all() includes PATCH_BY_ID.
            assertThat(code).contains("public CompanyRepository getCompanyRepository()");
            final long repoFieldCount = code.lines().filter(l -> l.contains("private final CompanyRepository")).count();
            assertThat(repoFieldCount).isEqualTo(1);
        }
    }
}
