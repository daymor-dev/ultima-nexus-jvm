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

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;

/**
 * Contributes Spring Data auditing annotations and fields to
 * generated entities.
 *
 * <p>
 * Registered via {@code META-INF/services} and loaded by the
 * processor's
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions}
 * registry. Runs after the JPA extension and after the Hibernate
 * extension (order {@value #SPRING_ORDER}) so Spring auditing
 * decorations are appended last.
 * </p>
 *
 * <p>
 * When {@link EntityGeneratorConfig#auditable()} is {@code true}, the
 * extension contributes four special fields (
 * {@code createdAt}, {@code lastModifiedAt}, {@code createdBy},
 * {@code lastModifiedBy}) along with matching getters, Lombok builder
 * properties, and the {@code AuditingEntityListener} class reference
 * that the base processor merges into the entity's
 * {@code @EntityListeners} annotation.
 * </p>
 *
 * {@snippet :
 *
 * // ServiceLoader discovers this class via
 * // META-INF/services/dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension
 * EntityGenerationExtension spring = new SpringAuditingEntityGenerationExtension();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SpringAuditingEntityGenerationExtension implements EntityGenerationExtension {

    /** Priority for the Spring auditing extension (after Hibernate's 200). */
    public static final int SPRING_ORDER = 300;

    /** The Spring Data annotations package. */
    private static final String SPRING_DATA_ANNOTATION = "org.springframework.data.annotation";

    /** The {@code @CreatedDate} annotation. */
    private static final ClassName CREATED_DATE = ClassName.get(SPRING_DATA_ANNOTATION, "CreatedDate");

    /** The {@code @LastModifiedDate} annotation. */
    private static final ClassName LAST_MODIFIED_DATE = ClassName.get(SPRING_DATA_ANNOTATION, "LastModifiedDate");

    /** The {@code @CreatedBy} annotation. */
    private static final ClassName CREATED_BY = ClassName.get(SPRING_DATA_ANNOTATION, "CreatedBy");

    /** The {@code @LastModifiedBy} annotation. */
    private static final ClassName LAST_MODIFIED_BY = ClassName.get(SPRING_DATA_ANNOTATION, "LastModifiedBy");

    /** Spring Data JPA {@code AuditingEntityListener}. */
    private static final ClassName AUDITING_ENTITY_LISTENER
        = ClassName.get("org.springframework.data.jpa.domain.support", "AuditingEntityListener");

    /** The JPA {@code @Column} annotation for the non-updatable timestamps. */
    private static final ClassName JPA_COLUMN = ClassName.get("jakarta.persistence", "Column");

    /** The {@code java.time.Instant} class. */
    private static final ClassName INSTANT = ClassName.get("java.time", "Instant");

    /** Field name for the creation-timestamp field. */
    private static final String CREATED_AT_FIELD = "createdAt";

    /** Field name for the last-modification-timestamp field. */
    private static final String LAST_MODIFIED_AT_FIELD = "lastModifiedAt";

    /** Field name for the creator identifier. */
    private static final String CREATED_BY_FIELD = "createdBy";

    /** Field name for the last-modifier identifier. */
    private static final String LAST_MODIFIED_BY_FIELD = "lastModifiedBy";

    /** The annotation member {@code "updatable"}. */
    private static final String UPDATABLE_MEMBER = "updatable";

    /** The boolean literal {@code "false"}. */
    private static final String FALSE_LITERAL = "false";

    /** The JavaPoet return-statement format. */
    private static final String RETURN_STATEMENT = "return $L";

    /** SQL type for the auditing timestamp columns. */
    private static final String TIMESTAMPTZ = "timestamptz";

    /** SQL type for the auditing author columns. */
    private static final String VARCHAR = "varchar";

    /** Database column name for the creation timestamp. */
    private static final String CREATED_AT_COLUMN = "created_at";

    /** Database column name for the last-modification timestamp. */
    private static final String LAST_MODIFIED_AT_COLUMN = "last_modified_at";

    /** Database column name for the creator identifier. */
    private static final String CREATED_BY_COLUMN = "created_by";

    /** Database column name for the last-modifier identifier. */
    private static final String LAST_MODIFIED_BY_COLUMN = "last_modified_by";

    @Override
    public int order() {

        return SPRING_ORDER;
    }

    @Override
    public List<SpecialColumn> specialColumns(final EntityMetadata metadata) {

        if (!metadata.auditable()) {

            return List.of();
        }
        return List.of(new SpecialColumn(CREATED_AT_COLUMN, TIMESTAMPTZ, true),
            new SpecialColumn(LAST_MODIFIED_AT_COLUMN, TIMESTAMPTZ, true),
            new SpecialColumn(CREATED_BY_COLUMN, VARCHAR, true),
            new SpecialColumn(LAST_MODIFIED_BY_COLUMN, VARCHAR, true));
    }

    @Override
    public SpecialFieldsContribution contributeSpecialFields(final EntityGenerationContext context) {

        final EntityGeneratorConfig config = castConfig(context);

        if (config == null || !config.auditable()) {

            return SpecialFieldsContribution.NONE;
        }

        final AnnotationSpec nullableSpec = AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build();
        final AnnotationSpec columnNotUpdatable
            = AnnotationSpec.builder(JPA_COLUMN).addMember(UPDATABLE_MEMBER, FALSE_LITERAL).build();

        final List<FieldSpec> fields = buildFields(columnNotUpdatable);
        final List<MethodSpec> getters = buildGetters();
        final List<PropertyDescriptor> builderProperties = buildBuilderProperties(nullableSpec);
        final List<ClassName> listeners = List.of(AUDITING_ENTITY_LISTENER);
        return new SpecialFieldsContribution(fields, getters, builderProperties, listeners);
    }

    private static List<FieldSpec> buildFields(final AnnotationSpec columnNotUpdatable) {

        final List<FieldSpec> fields = new ArrayList<>(4);
        fields.add(FieldSpec.builder(INSTANT, CREATED_AT_FIELD, Modifier.PRIVATE)
            .addAnnotation(CREATED_DATE)
            .addAnnotation(columnNotUpdatable)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build());
        fields.add(FieldSpec.builder(INSTANT, LAST_MODIFIED_AT_FIELD, Modifier.PRIVATE)
            .addAnnotation(LAST_MODIFIED_DATE)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build());
        fields.add(FieldSpec.builder(String.class, CREATED_BY_FIELD, Modifier.PRIVATE)
            .addAnnotation(CREATED_BY)
            .addAnnotation(columnNotUpdatable)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build());
        fields.add(FieldSpec.builder(String.class, LAST_MODIFIED_BY_FIELD, Modifier.PRIVATE)
            .addAnnotation(LAST_MODIFIED_BY)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build());
        return fields;
    }

    private static List<MethodSpec> buildGetters() {

        final List<MethodSpec> getters = new ArrayList<>(4);
        getters.add(MethodSpec.methodBuilder("getCreatedAt")
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(INSTANT)
            .addStatement(RETURN_STATEMENT, CREATED_AT_FIELD)
            .build());
        getters.add(MethodSpec.methodBuilder("getLastModifiedAt")
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(INSTANT)
            .addStatement(RETURN_STATEMENT, LAST_MODIFIED_AT_FIELD)
            .build());
        getters.add(MethodSpec.methodBuilder("getCreatedBy")
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_STATEMENT, CREATED_BY_FIELD)
            .build());
        getters.add(MethodSpec.methodBuilder("getLastModifiedBy")
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_STATEMENT, LAST_MODIFIED_BY_FIELD)
            .build());
        return getters;
    }

    private static List<PropertyDescriptor> buildBuilderProperties(final AnnotationSpec nullableSpec) {

        final TypeName stringType = TypeName.get(String.class);
        final List<PropertyDescriptor> properties = new ArrayList<>(4);
        properties
            .add(new PropertyDescriptor(CREATED_AT_FIELD, INSTANT, List.of(nullableSpec), false, false, false, null));
        properties.add(
            new PropertyDescriptor(LAST_MODIFIED_AT_FIELD, INSTANT, List.of(nullableSpec), false, false, false, null));
        properties.add(
            new PropertyDescriptor(CREATED_BY_FIELD, stringType, List.of(nullableSpec), false, false, false, null));
        properties.add(new PropertyDescriptor(LAST_MODIFIED_BY_FIELD, stringType, List.of(nullableSpec), false, false,
            false, null));
        return properties;
    }

    private static @Nullable EntityGeneratorConfig castConfig(final EntityGenerationContext context) {

        final Object raw = context.generatorConfig();

        if (raw instanceof final EntityGeneratorConfig cfg) {

            return cfg;
        }
        return null;
    }
}
