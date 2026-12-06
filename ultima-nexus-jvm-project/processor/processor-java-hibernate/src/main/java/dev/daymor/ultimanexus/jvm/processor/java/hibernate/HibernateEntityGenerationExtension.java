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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.IdStrategyConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Contributes Hibernate-specific annotations to generated entities.
 *
 * <p>
 * Registered via {@code META-INF/services} and loaded by the
 * {@code processor-java-jpa} processor's
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions}
 * registry. Runs after the JPA extension (order {@value #HIBERNATE_ORDER})
 * so Hibernate annotations are appended to entities, id fields, and
 * scalar fields that the JPA module has already stamped.
 * </p>
 *
 * <p>
 * Owns emission of:
 * </p>
 * <ul>
 * <li><b>Class-level:</b> {@code @SoftDelete},
 * {@code @NaturalIdCache}, {@code @Immutable},
 * {@code @DynamicInsert}, {@code @DynamicUpdate}.</li>
 * <li><b>Id field:</b> {@code @UuidGenerator(style = VERSION_7)}
 * (pairs with the JPA {@code @GeneratedValue} already on the field),
 * {@code @Tsid} (Hypersistence — replaces
 * {@code @GeneratedValue}).</li>
 * <li><b>Scalar field:</b> {@code @NaturalId} when the user marked
 * the field as a business key (framework {@code @BusinessKey} or
 * Hibernate {@code @NaturalId}) and no {@code @Formula} conflicts.
 * {@code @JdbcTypeCode(SqlTypes.JSON)} for JSON-column fields.</li>
 * <li><b>Detection hooks:</b> {@link #isImplicitBusinessKey} detects
 * user {@code @NaturalId}; {@link #suppressesAutoDetection} suppresses
 * auto-detection for Hibernate marker annotations.</li>
 * <li><b>Identity methods:</b>
 * {@link #identityMethodBuilder()} contributes a proxy-aware
 * {@code equals} / {@code hashCode} / {@code compareTo}.</li>
 * </ul>
 *
 * {@snippet :
 *
 * // ServiceLoader discovers this class via
 * // META-INF/services/dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension
 * EntityGenerationExtension hibernate = new HibernateEntityGenerationExtension();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HibernateEntityGenerationExtension implements EntityGenerationExtension {

    /** Priority for Hibernate extension — runs after JPA (100). */
    public static final int HIBERNATE_ORDER = 200;

    /** The Hibernate annotations package. */
    private static final String HIBERNATE_ANNOTATIONS = "org.hibernate.annotations";

    /** The Hibernate {@code org.hibernate.type} package. */
    private static final String HIBERNATE_TYPE = "org.hibernate.type";

    /** Hypersistence Utils package for {@code @Tsid}. */
    private static final String HYPERSISTENCE_ID = "io.hypersistence.utils.hibernate.id";

    /** Hibernate's {@code @Immutable} annotation. */
    private static final ClassName IMMUTABLE = ClassName.get(HIBERNATE_ANNOTATIONS, "Immutable");

    /** Hibernate's {@code @DynamicInsert} annotation. */
    private static final ClassName DYNAMIC_INSERT = ClassName.get(HIBERNATE_ANNOTATIONS, "DynamicInsert");

    /** Hibernate's {@code @DynamicUpdate} annotation. */
    private static final ClassName DYNAMIC_UPDATE = ClassName.get(HIBERNATE_ANNOTATIONS, "DynamicUpdate");

    /** FQN simple name for Hibernate's {@code @NaturalId}. */
    private static final String NATURAL_ID_NAME = "NaturalId";

    /** Hibernate's {@code @NaturalId} annotation. */
    private static final ClassName NATURAL_ID = ClassName.get(HIBERNATE_ANNOTATIONS, NATURAL_ID_NAME);

    /** FQN simple name for Hibernate's {@code @UuidGenerator}. */
    private static final String UUID_GENERATOR_NAME = "UuidGenerator";

    /** Hibernate's {@code @UuidGenerator} annotation. */
    private static final ClassName UUID_GENERATOR = ClassName.get(HIBERNATE_ANNOTATIONS, UUID_GENERATOR_NAME);

    /** Hibernate's {@code UuidGenerator.Style} enum. */
    private static final ClassName UUID_STYLE = ClassName.get(HIBERNATE_ANNOTATIONS, UUID_GENERATOR_NAME, "Style");

    /** Hibernate's {@code @JdbcTypeCode} annotation. */
    private static final ClassName JDBC_TYPE_CODE = ClassName.get(HIBERNATE_ANNOTATIONS, "JdbcTypeCode");

    /** Hibernate's {@code SqlTypes} enum. */
    private static final ClassName SQL_TYPES = ClassName.get(HIBERNATE_TYPE, "SqlTypes");

    /** Hypersistence {@code @Tsid} annotation. */
    private static final ClassName TSID = ClassName.get(HYPERSISTENCE_ID, "Tsid");

    /** JavaPoet type+literal format. */
    private static final String TYPE_LITERAL_FORMAT = "$T.$L";

    /** The {@code style} member name. */
    private static final String STYLE_MEMBER = "style";

    /** The {@code value} member name. */
    private static final String VALUE_MEMBER = "value";

    /** The UUID v7 style literal. */
    private static final String VERSION_7 = "VERSION_7";

    /** The SQL JSON-type literal. */
    private static final String JSON_LITERAL = "JSON";

    /** The UUIDv7 strategy key. */
    private static final String STRATEGY_UUID_V7 = "UUIDv7";

    /** The TSID strategy key. */
    private static final String STRATEGY_TSID = "TSID";

    @Override
    public int order() {

        return HIBERNATE_ORDER;
    }

    @Override
    public List<SpecialColumn> specialColumns(final EntityMetadata metadata) {

        final List<SpecialColumn> columns = new ArrayList<>(2);

        // Every column contributeSpecialFields adds to the entity is reported here too: this list is what the
        // migration creates, so a field left out of it maps a column no migrated database has.
        if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            columns.add(TenantIdFieldFactory.column());
        }

        // A JDBC, R2DBC or jOOQ entity maps no Hibernate soft delete: its flag column comes from its own backend, so
        // contributing it here too would create the column twice when both processors are on the path.
        if (metadata.softDelete() && !metadata.adapterPlan().hasFlagSoftDeleteStore()) {

            columns.add(new SpecialColumn("deleted", "boolean", false));
        }
        return Collections.unmodifiableList(columns);
    }

    @Override
    public SpecialFieldsContribution contributeSpecialFields(final EntityGenerationContext context) {

        final EntityGeneratorConfig config = castConfig(context);

        if (config == null) {

            return SpecialFieldsContribution.NONE;
        }
        final boolean tenantColumn = config.tenantScope().emitsDiscriminatorColumn();
        final boolean deletedColumn = SoftDeleteContributor.usesMappedColumnStrategy(config);
        SpecialFieldsContribution contribution = SpecialFieldsContribution.NONE;

        if (tenantColumn) {

            contribution = TenantIdFieldFactory.contribution();
        }

        if (deletedColumn) {

            contribution = merge(contribution, SoftDeleteColumnFieldFactory.contribution());
        }
        return contribution;
    }

    private static
        SpecialFieldsContribution merge(final SpecialFieldsContribution first, final SpecialFieldsContribution second) {

        final List<FieldSpec> fields = new ArrayList<>(first.fields());
        fields.addAll(second.fields());
        final List<MethodSpec> getters = new ArrayList<>(first.getters());
        getters.addAll(second.getters());
        final List<PropertyDescriptor> properties = new ArrayList<>(first.builderProperties());
        properties.addAll(second.builderProperties());
        final List<ClassName> listeners = new ArrayList<>(first.entityListeners());
        listeners.addAll(second.entityListeners());
        return new SpecialFieldsContribution(fields, getters, properties, listeners);
    }

    @Override
    public void contributeClassAnnotations(final TypeSpec.Builder typeBuilder, final EntityGenerationContext context) {

        final EntityGeneratorConfig config = castConfig(context);

        if (config == null) {

            return;
        }

        if (config.softDelete()) {

            SoftDeleteContributor.contribute(typeBuilder, config);
        }
        HibernateCacheContributor.contributeClassCache(typeBuilder, config);
        HibernateCacheContributor.contributeNaturalIdCache(typeBuilder, config);
        contributePersistenceAnnotations(typeBuilder, config);
    }

    private static
        void contributePersistenceAnnotations(final TypeSpec.Builder typeBuilder, final EntityGeneratorConfig config) {

        final PersistenceConfig persistence = config.persistenceConfig();

        if (persistence == null || persistence.isEmpty()) {

            return;
        }

        if (persistence.immutable()) {

            typeBuilder.addAnnotation(IMMUTABLE);
        }

        if (persistence.dynamicInsert()) {

            typeBuilder.addAnnotation(DYNAMIC_INSERT);
        }

        if (persistence.dynamicUpdate()) {

            typeBuilder.addAnnotation(DYNAMIC_UPDATE);
        }
    }

    @Override
    public void contributeIdField(
        final FieldSpec.Builder fieldBuilder, final TypeName idType, final EntityGenerationContext context) {

        final EntityGeneratorConfig config = castConfig(context);

        if (config == null) {

            return;
        }

        final IdStrategyConfig strategyConfig = config.idStrategyConfig();
        final String strategy = strategyConfig.resolveEffectiveStrategy(idType);

        if (STRATEGY_UUID_V7.equals(strategy)) {

            fieldBuilder.addAnnotation(AnnotationSpec.builder(UUID_GENERATOR)
                .addMember(STYLE_MEMBER, TYPE_LITERAL_FORMAT, UUID_STYLE, VERSION_7)
                .build());
        } else if (STRATEGY_TSID.equals(strategy)) {

            fieldBuilder.addAnnotation(TSID);
        }
    }

    @Override
    public void contributeScalarField(
        final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property,
        final EntityGenerationContext context) {

        final EntityGeneratorConfig config = castConfig(context);

        if (config == null) {

            return;
        }

        contributeNaturalId(fieldBuilder, property, config);
        contributeJdbcTypeCodeForJson(fieldBuilder, property, config);
    }

    @Override
    public void contributeRelationshipField(
        final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property,
        final EntityGenerationContext context) {

        final EntityGeneratorConfig config = castConfig(context);

        if (config == null || !config.cachedConfig().emitsJpaAnnotations()) {

            return;
        }

        if (property.relationship() == null || !property.relationship().isCollection()) {

            return;
        }
        HibernateCacheContributor.contributeCollectionCache(fieldBuilder, property.fieldName(), config);
    }

    @Override
    public boolean isImplicitBusinessKey(final SourceAnnotation annotation) {

        return HibernateAnnotationDetector.isNaturalId(annotation);
    }

    @Override
    public boolean suppressesAutoDetection(final SourceAnnotation annotation) {

        return HibernateAnnotationDetector.suppressesAutoDetection(annotation);
    }

    @Override
    public boolean suppressesScalarInference(final AnnotationSpec spec) {

        return HibernateAnnotationDetector.suppressesScalarInference(spec);
    }

    @Override
    public @Nullable AbstractIdentityMethodBuilder identityMethodBuilder() {

        return new HibernateIdentityMethodBuilder();
    }

    private static @Nullable EntityGeneratorConfig castConfig(final EntityGenerationContext context) {

        final Object raw = context.generatorConfig();

        if (raw instanceof final EntityGeneratorConfig cfg) {

            return cfg;
        }
        return null;
    }

    private void contributeNaturalId(
        final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property, final EntityGeneratorConfig config) {

        final BusinessKeyConfig businessKeys = config.businessKeyConfig();

        // Hibernate makes a natural id unique across the whole table; a row-level tenant-scoped business key is unique
        // within its tenant, so its table declares that constraint and its lookup is a query the tenant filter
        // confines.
        if (businessKeys == null
            || !businessKeys.contains(property.fieldName())
            || config.tenantScope().emitsDiscriminatorColumn()) {

            return;
        }

        if (property.annotations().stream().anyMatch(this::suppressesScalarInference)) {

            return;
        }
        fieldBuilder.addAnnotation(NATURAL_ID);
    }

    private static void contributeJdbcTypeCodeForJson(
        final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property, final EntityGeneratorConfig config) {

        if (!config.jsonColumns().containsKey(property.fieldName())) {

            return;
        }
        fieldBuilder.addAnnotation(AnnotationSpec.builder(JDBC_TYPE_CODE)
            .addMember(VALUE_MEMBER, TYPE_LITERAL_FORMAT, SQL_TYPES, JSON_LITERAL)
            .build());
    }
}
