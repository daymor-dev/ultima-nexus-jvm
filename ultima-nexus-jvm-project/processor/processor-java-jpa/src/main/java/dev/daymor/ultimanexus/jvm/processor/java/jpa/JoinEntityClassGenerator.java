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

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;

/**
 * Generates a JPA join entity and its {@code @Embeddable} composite
 * key class for {@code @ManyToMany} relationships that use an
 * intermediate entity (the default).
 *
 * <p>
 * For a relationship between {@code Student} and {@code Course},
 * this generator produces:
 * </p>
 * <ul>
 * <li>{@code StudentCourseId} — an {@code @Embeddable} composite
 * key with two ID columns.</li>
 * <li>{@code StudentCourseEntity} — an {@code @Entity} with
 * {@code @EmbeddedId}, two {@code @ManyToOne} references
 * (mapped via {@code @MapsId}), and proper
 * {@code equals}/{@code hashCode}.</li>
 * </ul>
 *
 * <p>
 * Using an intermediate entity over a bare {@code @JoinTable} is
 * the production best practice because it enables extra metadata
 * columns (timestamps, ordering), provides a proper lifecycle,
 * and prevents Hibernate's inefficient delete-all/re-insert
 * behavior on collection mutation.
 * </p>
 *
 * {@snippet :
 *
 * JoinEntityClassGenerator gen = new JoinEntityClassGenerator(new JoinEntityGeneratorConfig("com.example", "Student",
 *     "Course", ClassName.get("com.example", "StudentEntity"), ClassName.get("com.example", "CourseEntity"),
 *     TypeName.get(UUID.class), TypeName.get(UUID.class), "proc.Name"));
 *
 * List<JavaFile> files = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class JoinEntityClassGenerator {

    /** JPA annotation package. */
    private static final String JPA = "jakarta.persistence";

    /** {@code @Embeddable}. */
    private static final ClassName EMBEDDABLE = ClassName.get(JPA, "Embeddable");

    /** {@code @EmbeddedId}. */
    private static final ClassName EMBEDDED_ID = ClassName.get(JPA, "EmbeddedId");

    /** {@code @ManyToOne}. */
    private static final ClassName MANY_TO_ONE = ClassName.get(JPA, "ManyToOne");

    /** {@code @MapsId}. */
    private static final ClassName MAPS_ID = ClassName.get(JPA, "MapsId");

    /** {@code @JoinColumn}. */
    private static final ClassName JOIN_COLUMN = ClassName.get(JPA, "JoinColumn");

    /** The format pattern {@code "$T.$L"}. */
    private static final String TYPE_LITERAL = "$T.$L";

    /** Suffix for the composite key class. */
    private static final String ID_SUFFIX = "Id";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The annotation member {@code "fetch"}. */
    private static final String FETCH_MEMBER = "fetch";

    /** The fetch type {@code LAZY}. */
    private static final String LAZY = "LAZY";

    /** The fetch type {@code EAGER} (for @SoftDelete targets). */
    private static final String EAGER = "EAGER";

    /** JavaPoet field assignment pattern. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** JavaPoet return-field pattern. */
    private static final String RETURN_FIELD = "return $N";

    /** Parameter name shared by {@code equals} / {@code compareTo} signatures. */
    private static final String OTHER_PARAM = "other";

    /** Method name for the {@link Comparable#compareTo(Object)} override. */
    private static final String COMPARE_TO_METHOD = "compareTo";

    /** JavaPoet method name {@code equals}. */
    private static final String EQUALS = "equals";

    /** JavaPoet method name {@code hashCode}. */
    private static final String HASH_CODE = "hashCode";

    /** JavaPoet self-equality control flow. */
    private static final String SELF_CHECK = "if (this == obj)";

    /** JavaPoet return-true statement. */
    private static final String RETURN_TRUE = "return true";

    /** JavaPoet instanceof control flow. */
    private static final String INSTANCEOF_CHECK = "if (!(obj instanceof final $L other))";

    /** JavaPoet return-false statement. */
    private static final String RETURN_FALSE = "return false";

    /** Suffix for generated entity classes. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Code indent. */
    private static final String INDENT = "    ";

    /** The configuration for this generator. */
    private final JoinEntityGeneratorConfig config;

    /**
     * Creates a new join entity class generator.
     *
     * {@snippet :
     *
     * var config = new JoinEntityGeneratorConfig("com.example", "Student", "Course",
     *     ClassName.get("com.example", "StudentEntity"), ClassName.get("com.example", "CourseEntity"),
     *     TypeName.get(UUID.class), TypeName.get(UUID.class), "proc");
     *
     * JoinEntityClassGenerator gen = new JoinEntityClassGenerator(config);
     * }
     *
     * @param config the generator configuration
     */
    public JoinEntityClassGenerator(final JoinEntityGeneratorConfig config) {

        this.config = config;
    }

    /**
     * Generates the composite key class and the join entity class.
     *
     * {@snippet :
     * List<JavaFile> files = gen.generate();
     *
     * for (JavaFile file: files) {
     *
     *     file.writeTo(filer);
     * }
     * }
     *
     * @return a list containing the composite key file and the
     *         join entity file (in that order)
     */
    public List<JavaFile> generate() {

        return List.of(generateCompositeKey(), generateJoinEntity());
    }

    /**
     * Returns the generated join entity class name.
     *
     * @return the join entity class name
     */
    public ClassName joinEntityClassName() {

        return ClassName.get(config.packageName(),
            config.left().simpleName() + config.right().simpleName() + ENTITY_SUFFIX);
    }

    /**
     * Returns the generated composite key class name.
     *
     * @return the composite key class name
     */
    public ClassName compositeKeyClassName() {

        return ClassName.get(config.packageName(),
            config.left().simpleName() + config.right().simpleName() + ID_SUFFIX);
    }

    private JavaFile generateCompositeKey() {

        final String keyName = config.left().simpleName() + config.right().simpleName() + ID_SUFFIX;
        final ClassName keyType = ClassName.get(config.packageName(), keyName);
        final String leftField = decapitalize(config.left().simpleName()) + ID_SUFFIX;
        final String rightField = decapitalize(config.right().simpleName()) + ID_SUFFIX;
        final ParameterizedTypeName comparableType
            = ParameterizedTypeName.get(ClassName.get(Comparable.class), keyType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(keyName)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(Serializable.class)
            .addSuperinterface(comparableType)
            .addAnnotation(EMBEDDABLE)
            .addAnnotation(generatedAnnotation());

        addSerialVersionUid(builder, keyName);
        addColumnField(builder, config.left().idType(), leftField);
        addColumnField(builder, config.right().idType(), rightField);

        builder.addMethod(MethodSpec.constructorBuilder().build());
        addTwoArgConstructor(builder, config.left().idType(), leftField, config.right().idType(), rightField);

        addGetter(builder, leftField, config.left().idType());
        addGetter(builder, rightField, config.right().idType());
        addKeyEquals(builder, keyName, leftField, rightField);
        addKeyHashCode(builder, leftField, rightField);
        addKeyCompareTo(builder, keyType, leftField, rightField);

        return JavaFile.builder(config.packageName(), builder.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    private JavaFile generateJoinEntity() {

        final String entityName = config.left().simpleName() + config.right().simpleName() + ENTITY_SUFFIX;
        final ClassName keyType = compositeKeyClassName();
        final String leftField = decapitalize(config.left().simpleName());
        final String rightField = decapitalize(config.right().simpleName());
        final String tableName
            = toSnakeCase(config.left().simpleName()) + "_" + toSnakeCase(config.right().simpleName());

        final ClassName entityAnn = ClassName.get(JPA, ENTITY_SUFFIX);
        final ClassName tableAnn = ClassName.get(JPA, "Table");
        final ParameterizedTypeName identifiableType
            = ParameterizedTypeName.get(ClassName.get(Identifiable.class), keyType);

        final boolean jpaMapped = config.jpaMapped();
        final TypeSpec.Builder builder = TypeSpec.classBuilder(entityName)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(identifiableType)
            .addAnnotation(generatedAnnotation());

        if (jpaMapped) {

            builder.addAnnotation(entityAnn)
                .addAnnotation(AnnotationSpec.builder(tableAnn).addMember(NAME_MEMBER, "$S", tableName).build());
        }
        addSerialVersionUid(builder, entityName);

        final FieldSpec.Builder idField = FieldSpec.builder(keyType, "id", Modifier.PRIVATE);

        if (jpaMapped) {

            idField.addAnnotation(EMBEDDED_ID);
        }
        builder.addField(idField.build());
        addJoinSideField(builder, config.left().entityType(), leftField, config.left().softDelete(), jpaMapped);
        addJoinSideField(builder, config.right().entityType(), rightField, config.right().softDelete(), jpaMapped);

        builder.addMethod(MethodSpec.constructorBuilder().build());
        addJoinEntityConstructor(builder, keyType, leftField, rightField);

        addIdGetterOverride(builder, keyType);
        addGetter(builder, leftField, config.left().entityType());
        addGetter(builder, rightField, config.right().entityType());

        final AbstractIdentityMethodBuilder identityBuilder = config.identityMethodBuilder();
        builder.addMethod(identityBuilder.buildEquals())
            .addMethod(identityBuilder.buildHashCode())
            .addMethod(identityBuilder.buildCompareTo(identifiableType));

        return JavaFile.builder(config.packageName(), builder.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    private static void addColumnField(final TypeSpec.Builder builder, final TypeName type, final String field) {

        final ClassName column = ClassName.get(JPA, "Column");
        builder.addField(FieldSpec.builder(type, field, Modifier.PRIVATE)
            .addAnnotation(AnnotationSpec.builder(column).addMember(NAME_MEMBER, "$S", toSnakeCase(field)).build())
            .build());
    }

    private static void addTwoArgConstructor(
        final TypeSpec.Builder builder, final TypeName leftType, final String leftField, final TypeName rightType,
        final String rightField) {

        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(leftType, leftField)
            .addParameter(rightType, rightField)
            .addStatement(FIELD_ASSIGN, leftField, leftField)
            .addStatement(FIELD_ASSIGN, rightField, rightField)
            .build());
    }

    /**
     * Adds one side of the join as a field, mapped as a JPA association
     * only when the join entity is itself JPA-mapped.
     *
     * @param builder    the join entity under construction.
     * @param entityType the related entity type.
     * @param field      the field name.
     * @param softDelete whether the related entity is soft-deleted.
     * @param jpaMapped  whether to emit the JPA association annotations.
     */
    private void addJoinSideField(
        final TypeSpec.Builder builder, final ClassName entityType, final String field, final boolean softDelete,
        final boolean jpaMapped) {

        if (!jpaMapped) {

            builder.addField(FieldSpec.builder(entityType, field, Modifier.PRIVATE).build());
            return;
        }
        addManyToOneField(builder, entityType, field, softDelete);
    }

    private void addManyToOneField(
        final TypeSpec.Builder builder, final ClassName entityType, final String field, final boolean softDelete) {

        final ClassName fetchType = ClassName.get(JPA, "FetchType");
        final String fetch;

        if (softDelete) {

            fetch = EAGER;
        } else {

            fetch = LAZY;
        }
        builder.addField(FieldSpec.builder(entityType, field, Modifier.PRIVATE)
            .addAnnotation(
                AnnotationSpec.builder(MANY_TO_ONE).addMember(FETCH_MEMBER, TYPE_LITERAL, fetchType, fetch).build())
            .addAnnotation(AnnotationSpec.builder(MAPS_ID).addMember(VALUE_MEMBER, "$S", field + ID_SUFFIX).build())
            .addAnnotation(
                AnnotationSpec.builder(JOIN_COLUMN).addMember(NAME_MEMBER, "$S", toSnakeCase(field) + "_id").build())
            .build());
    }

    private void addJoinEntityConstructor(
        final TypeSpec.Builder builder, final ClassName keyType, final String leftField, final String rightField) {

        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(config.left().entityType(), leftField)
            .addParameter(config.right().entityType(), rightField)
            .addStatement(FIELD_ASSIGN, leftField, leftField)
            .addStatement(FIELD_ASSIGN, rightField, rightField)
            .addStatement("this.id = new $T($N.getId(), $N.getId())", keyType, leftField, rightField)
            .build());
    }

    private static void addGetter(final TypeSpec.Builder builder, final String field, final TypeName type) {

        builder.addMethod(MethodSpec.methodBuilder("get" + NamingConventions.capitalize(field))
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement(RETURN_FIELD, field)
            .build());
    }

    private static void addKeyEquals(
        final TypeSpec.Builder builder, final String className, final String leftField, final String rightField) {

        builder.addMethod(MethodSpec.methodBuilder(EQUALS)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(Object.class, "obj")
            .beginControlFlow(SELF_CHECK)
            .addStatement(RETURN_TRUE)
            .endControlFlow()
            .beginControlFlow(INSTANCEOF_CHECK, className)
            .addStatement(RETURN_FALSE)
            .endControlFlow()
            .addStatement("return $T.equals($N, other.$N) && $T.equals($N, other.$N)", Objects.class, leftField,
                leftField, Objects.class, rightField, rightField)
            .build());
    }

    private static
        void addKeyHashCode(final TypeSpec.Builder builder, final String leftField, final String rightField) {

        builder.addMethod(MethodSpec.methodBuilder(HASH_CODE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addStatement("return $T.hash($N, $N)", Objects.class, leftField, rightField)
            .build());
    }

    private static void addKeyCompareTo(
        final TypeSpec.Builder builder, final ClassName keyType, final String leftField, final String rightField) {

        builder.addMethod(MethodSpec.methodBuilder(COMPARE_TO_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addParameter(keyType, OTHER_PARAM)
            .addStatement("final int cmp = this.$N.compareTo(other.$N)", leftField, leftField)
            .beginControlFlow("if (cmp != 0)")
            .addStatement("return cmp")
            .endControlFlow()
            .addStatement("return this.$N.compareTo(other.$N)", rightField, rightField)
            .build());
    }

    private static void addIdGetterOverride(final TypeSpec.Builder builder, final ClassName keyType) {

        builder.addMethod(MethodSpec.methodBuilder("getId")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(keyType)
            .addStatement(RETURN_FIELD, "id")
            .build());
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED)
            .addMember(VALUE_MEMBER, "$S", config.processorName())
            .build();
    }

    private static void addSerialVersionUid(final TypeSpec.Builder builder, final String className) {

        builder.addField(
            FieldSpec.builder(long.class, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", (long) className.hashCode())
                .build());
    }

    private static String toSnakeCase(final String camelCase) {

        final StringBuilder sb = new StringBuilder();

        for (int i = 0; i < camelCase.length(); i++) {

            final char ch = camelCase.charAt(i);

            if (Character.isUpperCase(ch) && i > 0) {

                sb.append('_');
            }
            sb.append(Character.toLowerCase(ch));
        }
        return sb.toString();
    }

    private static String decapitalize(final String name) {

        if (name.isEmpty()) {

            return name;
        }
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }
}
