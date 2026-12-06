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

package dev.daymor.ultimanexus.jvm.processor.java.jdbc;

import java.util.List;
import java.util.Locale;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JdbcEntityClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class JdbcEntityClassGeneratorTest {

    /** The annotation of an aggregate-owned child collection. */
    private static final String MAPPED_COLLECTION = "@MappedCollection";

    /** The getter of the optimistic-locking version. */
    private static final String VERSION_GETTER = "public Long getVersion()";

    /** The field holding the last-modification instant. */
    private static final String LAST_MODIFIED_FIELD = "private Instant lastModifiedAt;";

    /** The getter of the last-modification instant. */
    private static final String LAST_MODIFIED_GETTER = "public Instant getLastModifiedAt()";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The many-to-many field name, absent from the generated entity. */
    private static final String TAGS_FIELD = "tags";

    /** The owning side's table, and the back-reference column stem. */
    private static final String OWNER_TABLE = "account";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    @Test
    void shouldCarryTableAnnotationWithSnakeCaseNameWhenGenerating() {

        final String code = generate();

        assertThat(code).as("@Table import").contains("import org.springframework.data.relational.core.mapping.Table;");
        assertThat(code).as("@Table on class").contains("@Table(\"account\")");
        assertThat(code).as("class shape").contains("class AccountEntity implements Identifiable<UUID>");
        assertThat(code).as("@Generated").contains("@Generated(\"test.Processor\")");
    }

    @Test
    void shouldAnnotateIdFieldWithSpringDataIdWhenGenerating() {

        final String code = generate();

        assertThat(code).as("@Id import").contains("import org.springframework.data.annotation.Id;");
        assertThat(code).as("@Id on id field").contains("@Id");
        assertThat(code).as("nullable id field").contains("private UUID id;");
    }

    @Test
    void shouldAnnotateScalarFieldWithColumnSnakeCaseNameWhenGenerating() {

        final String code = generate();

        assertThat(code).as("@Column import")
            .contains("import org.springframework.data.relational.core.mapping.Column;");
        assertThat(code).as("@Column snake-case").contains("@Column(\"holder_name\")");
        assertThat(code).as("scalar field").contains("private String holderName;");
        assertThat(code).as("scalar getter").contains("public String getHolderName()");
    }

    @Test
    void shouldMapVersionAsOptimisticLockingFieldWhenVersioned() {

        final String code
            = new JdbcEntityClassGenerator(metadataWith(null, PersistenceFlags.of(true, false, false)), PROCESSOR_NAME)
                .generate()
                .toString();

        assertThat(code).as("@Version on a column named version")
            .containsPattern("@Version\\s+@Column\\(\"version\"\\)\\s+@Nullable\\s+private Long version;")
            .contains(VERSION_GETTER)
            .contains("Builder version(");
    }

    @Test
    void shouldMapSoftDeleteFlagAsInsertOnlyColumnWhenSoftDeleted() {

        final String code
            = new JdbcEntityClassGenerator(metadataWith(null, PersistenceFlags.of(false, false, true)), PROCESSOR_NAME)
                .generate()
                .toString();

        assertThat(code).as("@InsertOnlyProperty import")
            .contains("import org.springframework.data.relational.core.mapping.InsertOnlyProperty;");
        // Insert-only is what keeps a stale entity write from resurrecting a deleted row: only the
        // soft-delete operations may change the flag after the row exists.
        assertThat(code).as("an insert-only flag column named deleted")
            .containsPattern("@InsertOnlyProperty\\s+@Column\\(\"deleted\"\\)\\s+private boolean deleted;");
        assertThat(code).as("the flag is not part of the entity's builder or equality")
            .doesNotContain("Builder deleted(")
            .doesNotContain("this.deleted,")
            .doesNotContain("Objects.equals(deleted");
    }

    @Test
    void shouldMapTenantAsInsertOnlyMarkedColumnWhenTenantScopedRowLevel() {

        final String code = new JdbcEntityClassGenerator(metadataWith(null, new PersistenceFlags(false, false, false,
            TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), OwnershipConfig.none())), PROCESSOR_NAME).generate()
            .toString();

        // The runtime finds the tenant property by the marker, and insert-only keeps a write from moving a row to
        // another tenant: only an insert writes it, with the request's tenant.
        assertThat(code).as("a marked insert-only tenant column named tenant_id")
            .containsPattern("@JdbcTenantColumn\\s+@InsertOnlyProperty\\s+@Column\\(\"tenant_id\"\\)\\s+@Nullable\\s+"
                + "private String tenantId;")
            .contains("import dev.daymor.ultimanexus.jvm.infrastructure.jdbc.JdbcTenantColumn;");
        assertThat(code).as("the tenant is not part of the entity's builder or equality")
            .doesNotContain("Builder tenantId(")
            .doesNotContain("this.tenantId,")
            .doesNotContain("Objects.equals(tenantId");
    }

    @Test
    void shouldCarryNoTenantColumnWhenNotTenantScoped() {

        assertThat(generate()).doesNotContain("tenantId").doesNotContain("JdbcTenantColumn");
    }

    @Test
    void shouldMapFourAuditColumnsWhenAuditable() {

        final String code = auditable();

        assertThat(code).as("the instant and author of the creation and of the last modification")
            .contains("private Instant createdAt;")
            .contains(LAST_MODIFIED_FIELD)
            .contains("private String createdBy;")
            .contains("private String lastModifiedBy;")
            .contains("@Column(\"created_at\")")
            .contains("@Column(\"last_modified_at\")")
            .contains("@Column(\"created_by\")")
            .contains("@Column(\"last_modified_by\")");
        assertThat(code).as("the adapter stamps them through the builder and reads them through the getters")
            .contains("Builder createdAt(")
            .contains("Builder lastModifiedBy(")
            .contains(LAST_MODIFIED_GETTER)
            .contains("public String getCreatedBy()");
    }

    @Test
    void shouldWriteCreationColumnsOnlyOnInsertWhenAuditable() {

        final String code = auditable();

        // Insert-only is what keeps a replacement built from a model that has no audit data from blanking who created
        // the row; the last-modification pair is rewritten by every write.
        assertThat(code).containsPattern("@InsertOnlyProperty\\s+@Column\\(\"created_at\"\\)")
            .containsPattern("@InsertOnlyProperty\\s+@Column\\(\"created_by\"\\)")
            .doesNotContainPattern("@InsertOnlyProperty\\s+@Column\\(\"last_modified_at\"\\)")
            .doesNotContainPattern("@InsertOnlyProperty\\s+@Column\\(\"last_modified_by\"\\)");
    }

    @Test
    void shouldCarryNoAuditColumnWhenNotAuditable() {

        assertThat(generate()).doesNotContain("createdAt").doesNotContain("lastModified").doesNotContain("createdBy");
    }

    @Test
    void shouldCarryVersionAndAuditColumnsTogetherWhenBoth() {

        final String code
            = new JdbcEntityClassGenerator(metadataWith(null, PersistenceFlags.of(true, true, false)), PROCESSOR_NAME)
                .generate()
                .toString();

        assertThat(code).contains("private Long version;")
            .contains(LAST_MODIFIED_FIELD)
            .contains(VERSION_GETTER)
            .contains(LAST_MODIFIED_GETTER);
    }

    @Test
    void shouldCarryNoSoftDeleteFlagWhenNotSoftDeleted() {

        final String code = generate();

        assertThat(code).as("no insert-only property").doesNotContain("InsertOnlyProperty");
        assertThat(code).as("no deleted field").doesNotContain("deleted");
    }

    @Test
    void shouldCarryNoVersionWhenNotVersioned() {

        assertThat(generate()).doesNotContain("@Version");
    }

    @Test
    void shouldNotEmitJpaMappingAnnotationsWhenGenerating() {

        final String code = generate();

        assertThat(code).as("no @Entity").doesNotContain("@Entity");
        assertThat(code).as("no jakarta.persistence").doesNotContain("jakarta.persistence");
        assertThat(code).as("no Hibernate-proxy identity").doesNotContain("HibernateProxy");
    }

    @Test
    void shouldNotEmitReactiveTypesWhenGenerating() {

        final String code = generate();

        assertThat(code).as("no Reactor Mono").doesNotContain("Mono");
        assertThat(code).as("no Reactor Flux").doesNotContain("Flux");
        assertThat(code).as("no Flow.Publisher").doesNotContain("Flow.Publisher");
    }

    @Test
    void shouldMapToOneAsAggregateReferenceWhenGenerating() {

        final String code = generateWith(relationshipProperty("owner", RelationshipDescriptor.Type.MANY_TO_ONE));

        assertThat(code).as("to-one becomes an id reference").contains("AggregateReference<OwnerEntity, UUID> owner");
        assertThat(code).as("no object-graph field").doesNotContain("private OwnerEntity owner");
    }

    @Test
    void shouldMapOwnedCollectionAsMappedCollectionWhenGenerating() {

        final String code = generateWith(relationshipProperty("lines", RelationshipDescriptor.Type.ONE_TO_MANY));

        assertThat(code).as("owned collection is a Set of the child entity").contains("Set<LinesEntity> lines");
        assertThat(code).as("back-reference column is explicit")
            .contains(MAPPED_COLLECTION)
            .contains("idColumn = \"" + OWNER_TABLE + "_id\"");
    }

    @Test
    void shouldHoldManyToManyAsTransientSetWhenGenerating() {

        final String code = generateWith(relationshipProperty(TAGS_FIELD, RelationshipDescriptor.Type.MANY_TO_MANY));

        assertThat(code).as("a join table is not part of either aggregate, so the field is not mapped")
            .contains("@Transient")
            .contains("Set<TagsEntity> tags")
            .doesNotContain("@Column(\"tags")
            .doesNotContain(MAPPED_COLLECTION);
        assertThat(code).as("the builder carries the members a write supplies").contains("Builder tags(");
    }

    private static
        PropertyDescriptor relationshipProperty(final String fieldName, final RelationshipDescriptor.Type type) {

        final String target = fieldName.substring(0, 1).toUpperCase(Locale.ROOT) + fieldName.substring(1);
        return new PropertyDescriptor(fieldName, STRING_TYPE, List.of(), false, false, false,
            RelationshipDescriptor.simple(type, ClassName.get(PACKAGE_NAME, target + "Entity"),
                ClassName.get(PACKAGE_NAME, target), OWNER_TABLE));
    }

    @Test
    void shouldCarryBeanValidationAnnotationsButNoOtherPropertyAnnotationsWhenGenerating() {

        final AnnotationSpec notBlank
            = AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "NotBlank")).build();
        final AnnotationSpec foreign = AnnotationSpec.builder(ClassName.get(PACKAGE_NAME, "Audited")).build();

        final String code = generateWith(
            new PropertyDescriptor("nickname", STRING_TYPE, List.of(notBlank, foreign), false, false, false, null));

        assertThat(code).as("an entity used as the request body is validated through its fields")
            .contains("@NotBlank")
            .doesNotContain("@Audited");
    }

    private static String auditable() {

        return new JdbcEntityClassGenerator(metadataWith(null, PersistenceFlags.of(false, true, false)), PROCESSOR_NAME)
            .generate()
            .toString();
    }

    private static String generate() {

        return new JdbcEntityClassGenerator(metadata(), PROCESSOR_NAME).generate().toString();
    }

    private static String generateWith(final PropertyDescriptor property) {

        return new JdbcEntityClassGenerator(metadataWith(property), PROCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata() {

        return metadataWith(null);
    }

    private static EntityMetadata metadataWith(final @Nullable PropertyDescriptor extra) {

        return metadataWith(extra, PersistenceFlags.NONE);
    }

    private static EntityMetadata metadataWith(final @Nullable PropertyDescriptor extra, final PersistenceFlags flags) {

        final List<PropertyDescriptor> base
            = List.of(new PropertyDescriptor("holderName", STRING_TYPE, List.of(), false, false, false, null));
        final List<PropertyDescriptor> scalars;

        if (extra == null) {

            scalars = base;
        } else {

            scalars = List.of(base.get(0), extra);
        }
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "AccountEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence(OWNER_TABLE, SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
