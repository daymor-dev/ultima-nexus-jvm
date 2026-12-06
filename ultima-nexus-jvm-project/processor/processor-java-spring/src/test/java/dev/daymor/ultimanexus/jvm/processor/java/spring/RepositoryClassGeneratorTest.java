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
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RepositoryClassGenerator} verifying the
 * generated Spring Data JPA repository interface structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RepositoryClassGeneratorTest {

    /** Expected repository save fragment. */
    private static final String REPO_SAVE = "RepositorySave<UUID, CompanyEntity>";

    /** Expected repository find-by-ID fragment. */
    private static final String REPO_FIND_BY_ID = "RepositoryFindById<UUID, CompanyEntity>";

    /** Expected repository exists-by-ID fragment. */
    private static final String REPO_EXISTS_BY_ID = "RepositoryExistsById<UUID, CompanyEntity>";

    /** Expected repository delete-by-ID fragment. */
    private static final String REPO_DELETE_BY_ID = "RepositoryDeleteById<UUID, CompanyEntity>";

    /** Expected repository filtered-PATCH fragment. */
    private static final String REPO_PATCH_FILTERED = "RepositoryPatchFiltered<UUID, CompanyEntity>";

    private static String generate(final EntityMetadata meta) {

        final JavaFile file = new RepositoryClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME).generate();
        return file.toString();
    }

    private static String generate(final EntityMetadata meta, final BulkConfig bulkConfig) {

        final JavaFile file = new RepositoryClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, true, false, false,
            List.of(), bulkConfig).generate();
        return file.toString();
    }

    @Nested
    class AllOperationsTests {

        @Test
        void shouldGenerateRepositoryWithAllFragments() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("public interface " + GeneratorTestHelper.ENTITY_NAME + "Repository");
            assertThat(code).contains("@Repository");
            assertThat(code).contains("@Generated");
            assertThat(code).contains(REPO_SAVE);
            assertThat(code).contains(REPO_FIND_BY_ID);
            assertThat(code).contains(REPO_EXISTS_BY_ID);
            assertThat(code).contains(REPO_DELETE_BY_ID);
        }
    }

    @Nested
    class SelectiveOperationsTests {

        @Test
        void shouldOnlyIncludeSaveFragment() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("SAVE"));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(REPO_SAVE);
            assertThat(code).doesNotContain("RepositoryFindById");
            assertThat(code).doesNotContain("RepositoryExistsById");
            assertThat(code).doesNotContain("RepositoryDeleteById");
        }

        @Test
        void shouldIncludeFindByIdWhenUpdateByIdSelected() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("UPDATE_BY_ID"));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(REPO_FIND_BY_ID);
            assertThat(code).contains(REPO_EXISTS_BY_ID);
        }

        @Test
        void shouldIncludeExistsByIdWhenDeleteByIdSelected() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("DELETE_BY_ID"));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(REPO_EXISTS_BY_ID);
            assertThat(code).contains(REPO_DELETE_BY_ID);
        }
    }

    @Nested
    class RelationshipMethodTests {

        /** Relationship field name. */
        private static final String DEPT = "department";

        /** Second relationship field name. */
        private static final String COMPANY = "company";

        @Test
        void shouldNotGenerateRelationshipMethodsWhenManyToOneFindEnabled() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all(),
                List.of(GeneratorTestHelper.manyToOneProperty(DEPT, true),
                    GeneratorTestHelper.manyToOneProperty(COMPANY, false)),
                SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert — derived M2O finder query methods and their
            // {@code @EntityGraph} eager-load directives are no
            // longer emitted on the repository; relationship
            // filtering surfaces directly on the typed
            // {@code {Entity}FilterRequest} record via flattened
            // properties such as {@code companyIdEq}.
            assertThat(code).doesNotContain("findByDepartmentId");
            assertThat(code).doesNotContain("findWithRelationsByDepartmentId");
            assertThat(code).doesNotContain("countByDepartmentId");
            assertThat(code).doesNotContain("existsByDepartmentId");
            assertThat(code).doesNotContain("@EntityGraph");
        }
    }

    @Nested
    class FilteredPatchApplierTests {

        @Test
        void shouldEmitEntityPatchApplierOverrideWhenSameMode() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta, BulkConfig.defaults());

            // Assert — SAME mode: entity == domain, so the repository
            // supplies the entity-bound applier directly.
            assertThat(code).contains(REPO_PATCH_FILTERED);
            assertThat(code).contains("default PatchApplier<CompanyEntity> patchApplier()");
            assertThat(code).contains("PatchApplierHolder.forEntity(CompanyEntity.class)");
        }

        @Test
        void shouldDropEntityPatchApplierOverrideWhenSplitMode() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta, BulkConfig.defaults());

            // Assert — SPLIT mode: no entity applier exists, so the
            // adapter drives the explicit-applier overload instead.
            assertThat(code).contains(REPO_PATCH_FILTERED);
            assertThat(code).doesNotContain("patchApplier()");
        }
    }

    @Nested
    class StateMachineFilteredReplacementTests {

        /** The state field of the probe's state machine. */
        private static final String STATE_FIELD = "status";

        @Test
        void shouldKeepEachRowsStateWhenFilteredReplacementRebuildsIt() {

            // Arrange
            final EntityMetadata meta = stateMachineMetadata();

            // Act
            final String code = generate(meta, BulkConfig.defaults());

            // Assert - the state moves only through transitions, so the template's state never lands.
            assertThat(code).contains("return template.toBuilder().id(row.getId()).status(row.getStatus()).build();")
                .doesNotContain("merged.status(template.getStatus())");
        }

        private static EntityMetadata stateMachineMetadata() {

            final ClassName status = ClassName.get("com.example", "CompanyStatus");
            return GeneratorTestHelper.stateMachineMetadata(CrudOperationSet.all(),
                List.of(new PropertyDescriptor(STATE_FIELD, status, List.of(), true, false, false, null)),
                new StateMachineDescriptor(STATE_FIELD, status, false,
                    List.of(new TransitionDescriptor("DRAFT", "open", "OPEN", "", null))));
        }
    }
}
