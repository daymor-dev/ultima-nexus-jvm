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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator} JPA relationship
 * annotation generation ({@code @ManyToOne}, {@code @OneToMany},
 * {@code @OneToOne}, {@code @ManyToMany}).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorRelationshipTest {

    /** Test package name. */
    private static final String PKG = "com.example";

    /** UUID ID type. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** Source type for generation. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PKG, "Department");

    /** Generated entity class name. */
    private static final String ENTITY_NAME = "DepartmentEntity";

    /** The owning side's field an inverse one-to-one is mapped by. */
    private static final String OWNER_FIELD = "owner";

    /** Processor canonical name. */
    private static final String PROC = "dev.daymor.ultimanexus.jvm.processor.java" + ".JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCL = Set.of("lombok");

    /** No-inheritance strategy. */
    private static final String NONE = "NONE";

    /** Default discriminator column. */
    private static final String DTYPE = "dtype";

    /** Target entity type. */
    private static final ClassName TARGET_ENTITY = ClassName.get(PKG, "CompanyEntity");

    /** Target source type. */
    private static final ClassName TARGET_SOURCE = ClassName.get(PKG, "Company");

    /** ManyToOne field name. */
    private static final String REL_FIELD = "company";

    /** Collection field name. */
    private static final String COLL_FIELD = "departments";

    /** Expected @ManyToOne prefix. */
    private static final String MANY_TO_ONE = "@ManyToOne(";

    /** Expected @JoinColumn prefix. */
    private static final String JOIN_COL = "@JoinColumn(";

    /** Expected lazy fetch type. */
    private static final String LAZY = "FetchType.LAZY";

    /** Expected persist cascade. */
    private static final String PERSIST = "CascadeType.PERSIST";

    /** Expected merge cascade. */
    private static final String MERGE = "CascadeType.MERGE";

    /** Common cascade list. */
    private static final List<String> PM_CASCADE = List.of("PERSIST", "MERGE");

    /** Field name for one-to-one tests. */
    private static final String PROFILE_FIELD = "profile";

    /** Field name for tags tests. */
    private static final String TAGS_FIELD = "tags";

    /** Field name for projects tests. */
    private static final String PROJECTS_FIELD = "projects";

    private EntityGeneratorConfig config(final List<PropertyDescriptor> props) {

        return config(props, false);
    }

    private EntityGeneratorConfig config(final List<PropertyDescriptor> props, final boolean emitMutableScalars) {

        return EntityGeneratorConfig.builder()
            .naming(PKG, ENTITY_NAME, SOURCE_TYPE, SourceKind.RECORD, "department")
            .inheritance(NONE, DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(props)
            .processing(new ProcessingContext(new DefaultIdentityMethodBuilder(), PROC, EXCL, emitMutableScalars))
            .build();
    }

    private RelationshipDescriptor manyToOne() {

        return RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE, TARGET_ENTITY, TARGET_SOURCE,
            REL_FIELD);
    }

    private PropertyDescriptor relProp(final RelationshipDescriptor rel) {

        return new PropertyDescriptor(REL_FIELD, TARGET_ENTITY, List.of(), false, false, false, rel);
    }

    @Nested
    class ManyToOneTests {

        @Test
        void shouldSetTheReferenceOnMutableEntity() {

            // Arrange — the DTO topology maps its model onto a managed row, which only a setter reaches
            final EntityGeneratorConfig mutable = config(List.of(relProp(manyToOne())), true);

            // Act
            final String code = new EntityClassGenerator(mutable).generate().toString();

            // Assert
            assertThat(code).contains("public void setCompany(final CompanyEntity company)");
        }

        @Test
        void shouldKeepTheReferenceGetterOnlyOnAnImmutableEntity() {

            // Act
            final String code = new EntityClassGenerator(config(List.of(relProp(manyToOne())))).generate().toString();

            // Assert
            assertThat(code).doesNotContain("setCompany(");
        }

        @Test
        void shouldHideTheLazyRowAndExposeAnIdReferenceAccessorPair() {

            // Act
            final String code = new EntityClassGenerator(config(List.of(relProp(manyToOne())))).generate().toString();

            // Assert
            assertThat(code).contains("@JsonIgnore\n    public CompanyEntity getCompany()");
            assertThat(code).contains("@JsonProperty(\"company\")");
            assertThat(code).contains("@JsonIncludeProperties(\"id\")");
            assertThat(code).contains("public CompanyEntity companyReference()");
            assertThat(code)
                .contains("return company == null ? null : CompanyEntity.builder().id(company.getId()).build()");
            assertThat(code).contains("void referenceCompany(@Nullable final CompanyEntity reference)");
        }

        @Test
        void shouldKeepTheMutableSetterOutOfTheJsonWhenTheRelationshipIsLazy() {

            // Act
            final String code
                = new EntityClassGenerator(config(List.of(relProp(manyToOne())), true)).generate().toString();

            // Assert
            assertThat(code).contains("@JsonIgnore\n    public void setCompany(");
        }

        @Test
        void shouldGenerateManyToOneWithLazyFetch() {

            // Arrange
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(relProp(manyToOne()))));

            // Act
            final JavaFile result = gen.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(MANY_TO_ONE);
            assertThat(code).contains(LAZY);
        }

        @Test
        void shouldGenerateAutoJoinColumn() {

            // Arrange
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(relProp(manyToOne()))));

            // Act
            final JavaFile result = gen.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(JOIN_COL);
            assertThat(code).contains("name = \"company_id\"");
        }

        @Test
        void shouldUseCustomJoinColumn() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(false, "", REL_FIELD, false),
                new RelationshipPersistence(false, List.of(), "fk_company", false), RelationshipCodegen.NONE);
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(relProp(rel))));

            // Act
            final JavaFile result = gen.generate();

            // Assert
            assertThat(result.toString()).contains("name = \"fk_company\"");
        }

        @Test
        void shouldImportJpaRelationshipTypes() {

            // Arrange
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(relProp(manyToOne()))));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).contains("import jakarta.persistence.ManyToOne;")
                .contains("import jakarta.persistence.JoinColumn;")
                .contains("import jakarta.persistence.FetchType;");
        }
    }

    @Nested
    class OneToManyTests {

        @Test
        void shouldGenerateOneToManyWithCascade() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(false, REL_FIELD, COLL_FIELD, false),
                new RelationshipPersistence(false, PM_CASCADE, "", false), RelationshipCodegen.NONE);
            final ParameterizedTypeName setType = ParameterizedTypeName.get(ClassName.get(Set.class), TARGET_ENTITY);
            final PropertyDescriptor prop
                = new PropertyDescriptor(COLL_FIELD, setType, List.of(), false, false, false, rel);
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(prop)));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).contains("@OneToMany(");
            assertThat(code).contains("mappedBy = \"company\"");
            assertThat(code).contains(PERSIST);
            assertThat(code).contains(MERGE);
        }

        @Test
        void shouldGenerateOrphanRemoval() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(false, REL_FIELD, COLL_FIELD, false),
                new RelationshipPersistence(true, PM_CASCADE, "", false), RelationshipCodegen.NONE);
            final ParameterizedTypeName setType = ParameterizedTypeName.get(ClassName.get(Set.class), TARGET_ENTITY);
            final PropertyDescriptor prop
                = new PropertyDescriptor(COLL_FIELD, setType, List.of(), false, false, false, rel);
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(prop)));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).contains("orphanRemoval = true");
        }
    }

    @Nested
    class OneToOneTests {

        @Test
        void shouldGenerateOneToOneWithLazyFetch() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_ONE, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(false, "", PROFILE_FIELD, false),
                new RelationshipPersistence(false, PM_CASCADE, "", false), RelationshipCodegen.NONE);
            final PropertyDescriptor prop
                = new PropertyDescriptor(PROFILE_FIELD, TARGET_ENTITY, List.of(), false, false, false, rel);
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(prop)));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).contains("@OneToOne(");
            assertThat(code).contains(LAZY);
            assertThat(code).contains(PERSIST);
        }

        @Test
        void shouldNameDeclaredJoinColumnWhenOneToOneOwnsTheKey() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_ONE, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(false, "", PROFILE_FIELD, false),
                new RelationshipPersistence(false, List.of(), "profile_fk", false), RelationshipCodegen.NONE);
            final PropertyDescriptor prop
                = new PropertyDescriptor(PROFILE_FIELD, TARGET_ENTITY, List.of(), false, false, false, rel);

            // Act
            final String code = new EntityClassGenerator(config(List.of(prop))).generate().toString();

            // Assert
            assertThat(code).containsSubsequence(JOIN_COL, "name = \"profile_fk\"");
        }

        @Test
        void shouldMapByOwnerWithoutJoinColumnWhenOneToOneIsInverse() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_ONE, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(true, OWNER_FIELD, PROFILE_FIELD, false),
                new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
            final PropertyDescriptor prop
                = new PropertyDescriptor(PROFILE_FIELD, TARGET_ENTITY, List.of(), false, false, false, rel);

            // Act
            final String code = new EntityClassGenerator(config(List.of(prop))).generate().toString();

            // Assert
            assertThat(code).contains("mappedBy = \"" + OWNER_FIELD + "\"").doesNotContain("@JoinColumn");
        }
    }

    @Nested
    class ManyToManyTests {

        @Test
        void shouldGenerateManyToManyAnnotation() {

            // Arrange
            final RelationshipDescriptor rel = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
                TARGET_ENTITY, TARGET_SOURCE, TAGS_FIELD);
            final ParameterizedTypeName setType = ParameterizedTypeName.get(ClassName.get(Set.class), TARGET_ENTITY);
            final PropertyDescriptor prop
                = new PropertyDescriptor(TAGS_FIELD, setType, List.of(), false, false, false, rel);
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(prop)));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).contains("@ManyToMany");
        }

        @Test
        void shouldGenerateMappedBy() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(false, "employees", PROJECTS_FIELD, false),
                new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
            final ParameterizedTypeName setType = ParameterizedTypeName.get(ClassName.get(Set.class), TARGET_ENTITY);
            final PropertyDescriptor prop
                = new PropertyDescriptor(PROJECTS_FIELD, setType, List.of(), false, false, false, rel);
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(prop)));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).contains("mappedBy = \"employees\"");
        }

        @Test
        void shouldNameDirectJoinTableAndColumnsAsTheMigrationDoes() {

            // Arrange
            final RelationshipDescriptor rel = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, TARGET_ENTITY, TARGET_SOURCE),
                new RelationshipMapping(false, "", TAGS_FIELD, false),
                new RelationshipPersistence(false, List.of(), "", true), RelationshipCodegen.NONE);
            final ParameterizedTypeName setType = ParameterizedTypeName.get(ClassName.get(Set.class), TARGET_ENTITY);
            final PropertyDescriptor prop
                = new PropertyDescriptor(TAGS_FIELD, setType, List.of(), false, false, false, rel);
            final EntityClassGenerator gen = new EntityClassGenerator(config(List.of(prop)));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).containsSubsequence("@JoinTable(", "name = \"department_company\"",
                "joinColumns = @JoinColumn(name = \"department_id\")",
                "inverseJoinColumns = @JoinColumn(name = \"company_id\")");
        }
    }

    @Nested
    class CombinationTests {

        @Test
        void shouldCombineScalarAndRelationshipFields() {

            // Arrange
            final PropertyDescriptor titleProp
                = new PropertyDescriptor("title", TypeName.get(String.class), List.of(), false, false, false, null);
            final EntityClassGenerator gen
                = new EntityClassGenerator(createConfig(List.of(titleProp, relProp(manyToOne()))));

            // Act
            final String code = gen.generate().toString();

            // Assert
            assertThat(code).contains("nullable = false");
            assertThat(code).contains(MANY_TO_ONE);
            assertThat(code).contains(JOIN_COL);
            assertThat(code).contains("private String title");
            assertThat(code).contains("private CompanyEntity company");
        }

        private EntityGeneratorConfig createConfig(final List<PropertyDescriptor> props) {

            return config(props);
        }
    }
}
