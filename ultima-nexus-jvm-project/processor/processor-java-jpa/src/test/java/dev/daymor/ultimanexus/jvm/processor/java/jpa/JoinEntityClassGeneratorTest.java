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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JoinEntityClassGenerator}.
 *
 * <p>
 * Verifies that the generator produces a correct
 * {@code @Embeddable} composite key class and a correct
 * {@code @Entity} join entity class for {@code @ManyToMany}
 * relationships.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JoinEntityClassGeneratorTest {

    /** Test package. */
    private static final String PKG = "com.example";

    /** Left entity simple name. */
    private static final String LEFT = "Student";

    /** Right entity simple name. */
    private static final String RIGHT = "Course";

    /** Left entity type. */
    private static final ClassName LEFT_ENTITY = ClassName.get(PKG, "StudentEntity");

    /** Right entity type. */
    private static final ClassName RIGHT_ENTITY = ClassName.get(PKG, "CourseEntity");

    /** UUID ID type. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** Processor name. */
    private static final String PROC = "dev.daymor.ultimanexus.jvm.processor.Test";

    /** Expected student join column name. */
    private static final String STUDENT_COL = "student_id";

    /** Expected course join column name. */
    private static final String COURSE_COL = "course_id";

    /** Expected join entity class name. */
    private static final String JOIN_ENTITY = "StudentCourseEntity";

    /** Expected composite key class name. */
    private static final String JOIN_KEY = "StudentCourseId";

    private JoinEntityClassGenerator createGenerator() {

        return new JoinEntityClassGenerator(
            JoinEntityGeneratorConfig.jpa(PKG, new JoinSide(LEFT, LEFT_ENTITY, UUID_TYPE, false),
                new JoinSide(RIGHT, RIGHT_ENTITY, UUID_TYPE, false), PROC, new DefaultIdentityMethodBuilder()));
    }

    @Test
    void shouldReturnCorrectClassNames() {

        // Arrange
        final JoinEntityClassGenerator gen = createGenerator();

        // Act & Assert
        assertThat(gen.joinEntityClassName()).isEqualTo(ClassName.get(PKG, JOIN_ENTITY));
        assertThat(gen.compositeKeyClassName()).isEqualTo(ClassName.get(PKG, JOIN_KEY));
    }

    @Nested
    class CompositeKeyTests {

        @Test
        void shouldGenerateEmbeddableAnnotation() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final List<JavaFile> files = gen.generate();
            final String code = files.getFirst().toString();

            // Assert
            assertThat(code).contains("@Embeddable");
            assertThat(code).contains("class StudentCourseId");
        }

        @Test
        void shouldImplementSerializable() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().getFirst().toString();

            // Assert
            assertThat(code).contains("implements Serializable");
        }

        @Test
        void shouldGenerateIdColumns() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().getFirst().toString();

            // Assert
            assertThat(code).contains(STUDENT_COL);
            assertThat(code).contains(COURSE_COL);
        }

        @Test
        void shouldGenerateEqualsAndHashCode() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().getFirst().toString();

            // Assert
            assertThat(code).contains("public boolean equals(");
            assertThat(code).contains("public int hashCode(");
            assertThat(code).contains("Objects.equals(");
            assertThat(code).contains("Objects.hash(");
        }

        @Test
        void shouldGenerateConstructorAndGetters() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().getFirst().toString();

            // Assert
            assertThat(code).contains("public StudentCourseId(UUID studentId, UUID courseId)");
            assertThat(code).contains("getStudentId()");
            assertThat(code).contains("getCourseId()");
        }

        @Test
        void shouldImplementComparableAndGenerateCompareTo() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().getFirst().toString();

            // Assert
            assertThat(code).contains("Comparable<StudentCourseId>");
            assertThat(code).contains("public int compareTo(StudentCourseId other)");
            assertThat(code).contains("this.studentId.compareTo(other.studentId)");
            assertThat(code).contains("this.courseId.compareTo(other.courseId)");
        }
    }

    @Nested
    class JoinEntityTests {

        @Test
        void shouldGenerateEntityAnnotation() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final List<JavaFile> files = gen.generate();
            final String code = files.get(1).toString();

            // Assert
            assertThat(code).contains("@Entity");
            assertThat(code).contains("class StudentCourseEntity");
        }

        @Test
        void shouldGenerateTableName() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().get(1).toString();

            // Assert
            assertThat(code).contains("name = \"student_course\"");
        }

        @Test
        void shouldGenerateEmbeddedId() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().get(1).toString();

            // Assert
            assertThat(code).contains("@EmbeddedId");
            assertThat(code).contains("StudentCourseId id");
        }

        @Test
        void shouldGenerateManyToOneWithMapsId() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().get(1).toString();

            // Assert
            assertThat(code).contains("FetchType.LAZY");
            assertThat(code).contains("@MapsId");
            assertThat(code).contains("studentId");
            assertThat(code).contains(STUDENT_COL);
            assertThat(code).contains("private StudentEntity student");
            assertThat(code).contains("courseId");
            assertThat(code).contains(COURSE_COL);
            assertThat(code).contains("private CourseEntity course");
        }

        @Test
        void shouldGenerateTwoArgConstructor() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().get(1).toString();

            // Assert
            assertThat(code).contains("public StudentCourseEntity(StudentEntity student, CourseEntity course)");
            assertThat(code).contains("new StudentCourseId(student.getId(), course.getId())");
        }

        @Test
        void shouldGenerateEntityEqualsAndHashCode() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().get(1).toString();

            // Assert
            assertThat(code).contains("public final boolean equals(");
            assertThat(code).contains("public final int hashCode(");
            assertThat(code).contains("getId()");
        }

        @Test
        void shouldImplementIdentifiableAndDelegateIdentityToBuilder() {

            // Arrange
            final JoinEntityClassGenerator gen = createGenerator();

            // Act
            final String code = gen.generate().get(1).toString();

            // Assert
            assertThat(code).contains("implements Identifiable<StudentCourseId>");
            assertThat(code).contains("public StudentCourseId getId()");
            assertThat(code).contains("public final int compareTo(final Identifiable<StudentCourseId> object)");
            assertThat(code).contains("getId().compareTo(object.getId())");
        }
    }
}
