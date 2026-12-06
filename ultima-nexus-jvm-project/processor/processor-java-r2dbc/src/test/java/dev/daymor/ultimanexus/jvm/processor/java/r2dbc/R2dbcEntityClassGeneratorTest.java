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

package dev.daymor.ultimanexus.jvm.processor.java.r2dbc;

import java.util.List;
import java.util.function.Function;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link R2dbcEntityClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class R2dbcEntityClassGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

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

    /** DSL-JSON's compile-time converter marker, the reactive stack's wire-type annotation. */
    private static final String COMPILED_JSON = "@CompiledJson";

    /** The closed all-args constructor a stack that never puts the entity on the wire keeps. */
    private static final String PRIVATE_ALL_ARGS_CONSTRUCTOR = "private AccountEntity(@Nullable final UUID id";

    /** The all-args constructor a same-package converter calls. */
    private static final String OPEN_ALL_ARGS_CONSTRUCTOR = "AccountEntity(@Nullable final UUID id";

    /** The no-arg constructor Spring Data reads by default. */
    private static final String PRIVATE_NO_ARG_CONSTRUCTOR = "private AccountEntity() {";

    /** DSL-JSON's annotation package. */
    private static final String DSL_JSON_PACKAGE = "com.dslplatform.json";

    /** DSL-JSON's compile-time converter marker simple name. */
    private static final String COMPILED_JSON_SIMPLE = "CompiledJson";

    /** The scalar property name the showcase entity declares. */
    private static final String HOLDER_NAME = "holderName";

    /** The generated entity simple name. */
    private static final String ACCOUNT_ENTITY = "AccountEntity";

    /** The request path the showcase entity is exposed at. */
    private static final String ACCOUNTS_PATH = "/accounts";

    /** Spring Data's explicit constructor-selection annotation. */
    private static final String PERSISTENCE_CREATOR = "@PersistenceCreator";

    /** The version getter the entity declares. */
    private static final String VERSION_GETTER = "public Long getVersion()";

    /** The last-modification instant field. */
    private static final String LAST_MODIFIED_FIELD = "private Instant lastModifiedAt;";

    /** The last-modification instant getter. */
    private static final String LAST_MODIFIED_GETTER = "public Instant getLastModifiedAt()";

    /** Generates the entity of a tenant-scoped type under a strategy. */
    private static final Function<TenantStrategyKind,
        String> TENANT_SCOPED = strategy -> new R2dbcEntityClassGenerator(
            metadataWith(
                new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none())),
            PROCESSOR_NAME).generate().toString();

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
    void shouldNotEmitJpaMappingAnnotationsWhenGenerating() {

        final String code = generate();

        assertThat(code).as("no @Entity").doesNotContain("@Entity");
        assertThat(code).as("no jakarta.persistence").doesNotContain("jakarta.persistence");
        assertThat(code).as("no Hibernate-proxy identity").doesNotContain("HibernateProxy");
    }

    @Test
    void shouldStampCallerSuppliedClassAnnotationsWhenGenerating() {

        final AnnotationSpec marker
            = AnnotationSpec.builder(ClassName.get(DSL_JSON_PACKAGE, COMPILED_JSON_SIMPLE)).build();

        final String code
            = new R2dbcEntityClassGenerator(metadata(), PROCESSOR_NAME, List.of(marker)).generate().toString();

        assertThat(code).as("the reactive stack sends the entity itself, so its serializer marker lands here")
            .contains(COMPILED_JSON)
            .contains("import com.dslplatform.json.CompiledJson;");
        assertThat(code).as("the generated converter builds the entity from its own package")
            .contains(OPEN_ALL_ARGS_CONSTRUCTOR)
            .doesNotContain(PRIVATE_ALL_ARGS_CONSTRUCTOR);
        assertThat(code)
            .as("the no-arg constructor is hidden, or the serializer binds setters this entity does not have")
            .contains(PRIVATE_NO_ARG_CONSTRUCTOR);
        assertThat(code).as("so the all-args constructor is named explicitly for the mapping layer")
            .contains(PERSISTENCE_CREATOR);
    }

    @Test
    void shouldStampNoExtraAnnotationsWhenNoneAreSupplied() {

        final String code = generate();

        assertThat(code).as("a blocking stack puts a DTO on the wire, so the entity carries no serializer marker")
            .doesNotContain(COMPILED_JSON);
        assertThat(code).as("and it stays closed, built only through its builder")
            .contains(PRIVATE_ALL_ARGS_CONSTRUCTOR);
        assertThat(code).as("with the no-arg constructor Spring Data reads by default left visible")
            .doesNotContain(PRIVATE_NO_ARG_CONSTRUCTOR)
            .doesNotContain(PERSISTENCE_CREATOR);
    }

    @Test
    void shouldHoldToOneAsEntityFieldOutsideTheMapping() {

        final AnnotationSpec marker
            = AnnotationSpec.builder(ClassName.get(DSL_JSON_PACKAGE, COMPILED_JSON_SIMPLE)).build();

        final String code
            = new R2dbcEntityClassGenerator(relatedMetadata(), PROCESSOR_NAME, List.of(marker)).generate().toString();

        assertThat(code).as("the association is a field, not a column: R2DBC maps none")
            .contains("@Transient")
            .contains("private BranchEntity branch")
            .doesNotContain("@Column(\"branch\")");
        assertThat(code).as("a compile-time serializer binds through the constructor covering every field")
            .contains("AccountEntity(@Nullable final UUID id, @Nullable final String holderName,\n"
                + "            @Nullable final BranchEntity branch)");
        assertThat(code)
            .as("while the persistence layer is handed the mapped columns only, since a transient "
                + "property cannot be a persistence-constructor argument")
            .contains(PERSISTENCE_CREATOR)
            .contains("private AccountEntity(@Nullable final UUID id, @Nullable final String holderName,\n"
                + "            @Nullable final UUID branchId) {");
    }

    @Test
    void shouldMapTheForeignKeyAsColumnBesideTheAssociation() {

        final String code = new R2dbcEntityClassGenerator(relatedMetadata(), PROCESSOR_NAME).generate().toString();

        // Mapped, the key is written with the row in one statement and read back with it — which is
        // what lets the adapter load a whole page's references in a single query.
        assertThat(code).as("the key is a column of the row")
            .contains("@Column(\"branch_id\")\n    @Nullable\n    private UUID branchId;");
        assertThat(code).as("readable by the adapter beside it, and by nothing on the wire")
            .contains("@Nullable\n    UUID branchId() {")
            .doesNotContain("public UUID branchId()")
            .doesNotContain("getBranchId()");
    }

    @Test
    void shouldDeriveTheForeignKeyFromTheAssociationWhenBuilt() {

        final String code = new R2dbcEntityClassGenerator(relatedMetadata(), PROCESSOR_NAME).generate().toString();

        // Taken from the reference rather than passed alongside it, so an instance can never be written
        // with a key that disagrees with the reference it carries.
        assertThat(code).as("the wide constructor derives the key")
            .contains("this.branchId = branch == null ? null : branch.getId();");
    }

    @Test
    void shouldSnakeCaseMultiWordReferenceColumnTheWayTheMigrationNamesIt() {

        final ClassName target = ClassName.get(PACKAGE_NAME, "Artwork");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, "ArtworkEntity"),
                target),
            new RelationshipMapping(false, "", "", false), new RelationshipPersistence(false, List.of(), "", false),
            RelationshipCodegen.NONE);

        final String code = new R2dbcEntityClassGenerator(
            metadataOf(
                List.of(new PropertyDescriptor("coverArt", target, List.of(), false, false, false, relationship))),
            PROCESSOR_NAME).generate().toString();

        assertThat(code).as("one name for the column, shared with the migration")
            .contains("@Column(\"cover_art_id\")")
            .doesNotContain("coverart_id");
    }

    private static EntityMetadata relatedMetadata() {

        final ClassName target = ClassName.get(PACKAGE_NAME, "Branch");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, "BranchEntity"),
                target),
            new RelationshipMapping(false, "", "", false), new RelationshipPersistence(false, List.of(), "", false),
            RelationshipCodegen.NONE);
        return metadataOf(
            List.of(new PropertyDescriptor(HOLDER_NAME, STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor("branch", target, List.of(), false, false, false, relationship)));
    }

    @Test
    void shouldCarryBeanValidationAnnotationsButNoOtherPropertyAnnotationsWhenGenerating() {

        final AnnotationSpec notBlank
            = AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "NotBlank")).build();
        final AnnotationSpec foreign = AnnotationSpec.builder(ClassName.get(PACKAGE_NAME, "Audited")).build();
        final String code = new R2dbcEntityClassGenerator(metadataOf(List.of(
            new PropertyDescriptor(HOLDER_NAME, STRING_TYPE, List.of(notBlank, foreign), false, false, false, null))),
            PROCESSOR_NAME).generate().toString();

        assertThat(code).as("an entity used as the request body is validated through its fields")
            .contains("@NotBlank")
            .doesNotContain("@Audited");
    }

    @Test
    void shouldMapVersionAsOptimisticLockingFieldWhenVersioned() {

        final String code = generateVersioned();

        assertThat(code).as("@Version import").contains("import org.springframework.data.annotation.Version;");
        assertThat(code).as("@Version on a column named version")
            .containsPattern("@Version\\s+@Column\\(\"version\"\\)\\s+@Nullable\\s+private Long version;");
        assertThat(code).as("version getter").contains(VERSION_GETTER);
        assertThat(code).as("version reaches the builder").contains("Builder version(");
        assertThat(code).as("version is carried by toBuilder").contains(".version(this.version)");
    }

    @Test
    void shouldCarryNoVersionWhenNotVersioned() {

        final String code = generate();

        assertThat(code).as("no @Version").doesNotContain("@Version");
        assertThat(code).as("no version field").doesNotContain("version;");
    }

    @Test
    void shouldMapSoftDeleteFlagAsInsertOnlyColumnWhenSoftDeleted() {

        final String code = generateSoftDeleted();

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
    void shouldMapFourAuditColumnsWhenAuditable() {

        final String code = generateAuditable();

        assertThat(code).as("the instant and author of the creation and of the last modification")
            .contains("private Instant createdAt;")
            .contains(LAST_MODIFIED_FIELD)
            .contains("private String createdBy;")
            .contains("private String lastModifiedBy;")
            .contains("@Column(\"created_at\")")
            .contains("@Column(\"last_modified_at\")")
            .contains("@Column(\"created_by\")")
            .contains("@Column(\"last_modified_by\")");
        assertThat(code).as("the adapter stamps them through the builder and the controller reads them")
            .contains("Builder createdAt(")
            .contains("Builder lastModifiedBy(")
            .contains(LAST_MODIFIED_GETTER)
            .contains("public String getCreatedBy()");
    }

    @Test
    void shouldWriteCreationColumnsOnlyOnInsertWhenAuditable() {

        final String code = generateAuditable();

        // Insert-only is what keeps a replacement built from a request, which carries no audit data, from blanking who
        // created the row; the last-modification pair is rewritten by every write.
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
            = new R2dbcEntityClassGenerator(metadataWith(PersistenceFlags.of(true, true, false)), PROCESSOR_NAME)
                .generate()
                .toString();

        assertThat(code).contains("private Long version;")
            .contains(LAST_MODIFIED_FIELD)
            .contains(VERSION_GETTER)
            .contains(LAST_MODIFIED_GETTER);
    }

    @Test
    void shouldMapTenantAsInsertOnlyMarkedColumnOnlyWhenTenantScopedRowLevel() {

        final String code = TENANT_SCOPED.apply(TenantStrategyKind.ROW_LEVEL);

        // The confined template finds the tenant property by the marker, and insert-only keeps a write from moving a
        // row to another tenant: only an insert writes it, with the pipeline's tenant.
        assertThat(code).as("a marked insert-only tenant column named tenant_id")
            .containsPattern("@R2dbcTenantColumn\\s+@InsertOnlyProperty\\s+@Column\\(\"tenant_id\"\\)\\s+@Nullable\\s+"
                + "private String tenantId;")
            .contains("import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.R2dbcTenantColumn;");
        assertThat(code).as("the tenant is not part of the model: no builder, constructor or equality")
            .doesNotContain("Builder tenantId(")
            .doesNotContain("this.tenantId,")
            .doesNotContain("Objects.equals(tenantId");
        assertThat(TENANT_SCOPED.apply(TenantStrategyKind.SCHEMA)).as("each tenant's schema holds its own rows")
            .doesNotContain("tenant_id")
            .doesNotContain("R2dbcTenantColumn");
    }

    @Test
    void shouldCarryNoSoftDeleteFlagWhenNotSoftDeleted() {

        final String code = generate();

        assertThat(code).as("no insert-only property").doesNotContain("InsertOnlyProperty");
        assertThat(code).as("no deleted field").doesNotContain("deleted");
    }

    private static String generateSoftDeleted() {

        return new R2dbcEntityClassGenerator(metadataWith(PersistenceFlags.of(false, false, true)), PROCESSOR_NAME)
            .generate()
            .toString();
    }

    private static String generateAuditable() {

        return new R2dbcEntityClassGenerator(metadataWith(PersistenceFlags.of(false, true, false)), PROCESSOR_NAME)
            .generate()
            .toString();
    }

    private static String generateVersioned() {

        return new R2dbcEntityClassGenerator(metadataWith(flagsVersioned()), PROCESSOR_NAME).generate().toString();
    }

    private static PersistenceFlags flagsVersioned() {

        return PersistenceFlags.of(true, false, false);
    }

    private static String generate() {

        return new R2dbcEntityClassGenerator(metadata(), PROCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata() {

        return metadataOf(
            List.of(new PropertyDescriptor(HOLDER_NAME, STRING_TYPE, List.of(), false, false, false, null)));
    }

    private static EntityMetadata metadataWith(final PersistenceFlags flags) {

        return metadataOf(
            List.of(new PropertyDescriptor(HOLDER_NAME, STRING_TYPE, List.of(), false, false, false, null)), flags);
    }

    private static EntityMetadata metadataOf(final List<PropertyDescriptor> properties) {

        return metadataOf(properties, PersistenceFlags.NONE);
    }

    private static EntityMetadata metadataOf(final List<PropertyDescriptor> properties, final PersistenceFlags flags) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ACCOUNT_ENTITY))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), ACCOUNTS_PATH)
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
