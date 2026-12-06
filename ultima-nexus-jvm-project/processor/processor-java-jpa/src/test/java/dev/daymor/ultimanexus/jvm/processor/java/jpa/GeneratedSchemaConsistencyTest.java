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

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.MigrationScriptReader;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaConsistency;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaMismatch;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies, without a database, that for every entity shape the generators
 * support the migration creates exactly the tables, columns, column types,
 * and sequences the generated JPA mapping expects — the check the
 * persistence provider's startup schema validation performs, reporting every
 * mismatch in one failure instead of one per boot.
 *
 * <p>
 * Each case generates the entity through {@link EntityClassGenerator} with
 * the persistence extensions on the classpath and the migration through the
 * migration registrar fed by {@link JpaRelationalMapping}, exactly as a
 * compilation does, then compares the two with {@link SchemaConsistency}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GeneratedSchemaConsistencyTest {

    /** The entity the relationship shapes are anchored on. */
    private static final String COMPANY = "Company";

    /** The owner of a secondary table. */
    private static final String EMPLOYEE_NAME = "Employee";

    /** The secondary table the employee declares. */
    private static final String EMPLOYEE_DETAILS = "employee_details";

    /** The field routed to the secondary table. */
    private static final String BIO = "bio";

    /** The text field most shapes declare. */
    private static final String NAME = "name";

    /** The declared id sequence. */
    private static final String PAYMENT_SEQUENCE = "payment_seq";

    /** The allocation size of the declared id sequence. */
    private static final int ALLOCATION_SIZE = 25;

    /** The width a sized text field declares. */
    private static final int NICKNAME_LENGTH = 80;

    /** The annotation marking a field as full-text searchable. */
    private static final String SEARCHABLE_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.Searchable";

    /** The strategy storing a whole hierarchy in one table. */
    private static final String SINGLE_TABLE = "SINGLE_TABLE";

    /** The strategy joining each subtype table to its parent's. */
    private static final String JOINED = "JOINED";

    /** The strategy giving each concrete type a complete table. */
    private static final String TABLE_PER_CLASS = "TABLE_PER_CLASS";

    /** The component of a strongly-typed identifier. */
    private static final String WRAPPED_VALUE = "value";

    /** The entity drawing its id from a declared sequence. */
    private static final String PAYMENT = "Payment";

    /** The increment the drifted migration creates the sequence with. */
    private static final String DRIFTED_INCREMENT = "INCREMENT BY 1";

    /** The entity keyed by a composite key. */
    private static final String ENROLLMENT = "Enrollment";

    /** The first component of the composite key. */
    private static final String STUDENT_ID = "studentId";

    /** The second component of the composite key. */
    private static final String COURSE_CODE = "courseCode";

    /** The entity referencing the company. */
    private static final String DEPARTMENT = "Department";

    /** The field referencing the company. */
    private static final String COMPANY_FIELD = "company";

    /** The owning side of the many-to-many. */
    private static final String TAGS = "tags";

    /** The owning side of the one-to-one. */
    private static final String PERSON = "Person";

    /** The field owning the one-to-one. */
    private static final String PASSPORT_FIELD = "passport";

    /** The inverse side of the one-to-one. */
    private static final String PASSPORT = "Passport";

    /** The ordered element collection. */
    private static final String ALIASES = "aliases";

    /** The distinct element collection of enum values. */
    private static final String ROLES = "roles";

    /** The JSON document field. */
    private static final String PREFERENCES = "preferences";

    @Test
    void shouldCreateEveryScalarColumnWithTheTypeTheMappingExpectsWhenFieldsCoverEachSupportedType() {

        // Arrange
        final GeneratedSchema schema = new GeneratedSchema().add(scalars(), SchemaShapes.plain());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldCreateKeysAndSequencesTheMappingExpectsWhenIdsUseEveryStrategy() {

        // Arrange
        final GeneratedSchema schema = identifierStrategies(new GeneratedSchema());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldCreateReferenceColumnsAndJoinTablesTheMappingExpectsWhenEntitiesAreRelated() {

        // Arrange
        final GeneratedSchema schema = relationships(new GeneratedSchema());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldCreateCollectionTablesAndDocumentColumnsTheMappingExpectsWhenFieldsAreCollections() {

        // Arrange
        final GeneratedSchema schema = collections(new GeneratedSchema());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldCreateSearchVectorColumnTheMappingValidatesWhenEntityIsSearchable() {

        // Arrange
        final GeneratedSchema schema = searchable(new GeneratedSchema());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldLayOutTablesTheMappingExpectsWhenEntitiesUseEveryInheritanceStrategy() {

        // Arrange
        final GeneratedSchema schema = hierarchies(new GeneratedSchema());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldCreateSecondaryTableTheMappingExpectsWhenFieldIsRoutedToIt() {

        // Arrange
        final GeneratedSchema schema = new GeneratedSchema().add(employee(), SchemaShapes.plain());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldCreateVersionAndDeletionColumnsTheMappingExpectsWhenEntityIsVersionedAndSoftDeleted() {

        // Arrange
        final PersistenceFlags flags
            = new PersistenceFlags(true, false, true, TenantScope.NONE, OwnershipConfig.none());
        final GeneratedSchema schema
            = new GeneratedSchema().add(
                SchemaShapes.entity("Article", SchemaShapes.UUID,
                    List.of(SchemaShapes.scalar(NAME, SchemaShapes.STRING)), PersistenceConfig.EMPTY, flags),
                SchemaShapes.plain());

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldAgreeOnTheWholeSchemaWhenEveryShapeIsCompiledTogether() {

        // Arrange
        final GeneratedSchema schema = collections(searchable(hierarchies(relationships(identifierStrategies(
            new GeneratedSchema().add(scalars(), SchemaShapes.plain()).add(employee(), SchemaShapes.plain()))))));

        // Act
        final List<SchemaMismatch> mismatches = schema.mismatches();

        // Assert
        assertThat(mismatches).as(SchemaConsistency.describe(mismatches)).isEmpty();
    }

    @Test
    void shouldReportEveryMismatchWhenTheMigrationDiffersFromTheMapping() {

        // Arrange
        final GeneratedSchema schema = new GeneratedSchema().add(scalars(), SchemaShapes.plain())
            .add(SchemaShapes.entity(PAYMENT, SchemaShapes.LONG, List.of()),
                SchemaShapes.identifiedBy(sequenceOf(PAYMENT_SEQUENCE)));
        final List<String> drifted = new ArrayList<>();

        for (final String script: schema.migrationScripts().values()) {

            drifted.add(script.replace("  title varchar(255) not null,\n", "")
                .replace("  quantity integer not null", "  quantity varchar not null")
                .replace("INCREMENT BY " + ALLOCATION_SIZE, DRIFTED_INCREMENT));
        }

        // Act
        final List<SchemaMismatch> mismatches
            = SchemaConsistency.compare(schema.mapped(), MigrationScriptReader.read(drifted));

        // Assert
        assertThat(SchemaConsistency.describe(mismatches))
            .isEqualTo("The generated migration does not create the schema the generated JPA mapping expects "
                + "(3 mismatches); a database migrated with these scripts fails schema validation at startup:\n"
                + "  - column product.title is mapped as varchar(255) but the migration does not create it\n"
                + "  - column product.quantity is mapped as integer but the migration creates it as varchar\n"
                + "  - sequence payment_seq is mapped with allocationSize 25 but the migration creates it with "
                + DRIFTED_INCREMENT);
    }

    private static EntityMetadata scalars() {

        return SchemaShapes.entity("Product", SchemaShapes.UUID,
            List.of(SchemaShapes.scalar("title", SchemaShapes.STRING), SchemaShapes.sized("nickname", NICKNAME_LENGTH),
                SchemaShapes.scalar("quantity", TypeName.INT.box()), SchemaShapes.scalar("rank", SchemaShapes.LONG),
                SchemaShapes.scalar("price", ClassName.get(BigDecimal.class)),
                SchemaShapes.scalar("weight", TypeName.DOUBLE.box()),
                SchemaShapes.scalar("active", TypeName.BOOLEAN.box()),
                SchemaShapes.scalar("releasedOn", ClassName.get(LocalDate.class)),
                SchemaShapes.scalar("publishedAt", ClassName.get(Instant.class)),
                SchemaShapes.scalar("updatedAt", ClassName.get(LocalDateTime.class)),
                SchemaShapes.scalar("picture", ArrayTypeName.of(TypeName.BYTE)),
                SchemaShapes.scalar("reference", SchemaShapes.UUID),
                SchemaShapes.scalar("gracePeriod", ClassName.get(Duration.class)), SchemaShapes.enumerated("status")));
    }

    private static GeneratedSchema identifierStrategies(final GeneratedSchema schema) {

        final ClassName wrapper = ClassName.get(SchemaShapes.PACKAGE_NAME, "AccountIdEmbeddable");
        final EntityJpaDetections.CompositeKeyInfo stronglyTyped = new EntityJpaDetections.CompositeKeyInfo(wrapper,
            null, List.of("id"), List.of(new CompositeKeyClassGenerator.KeyComponent(WRAPPED_VALUE, SchemaShapes.UUID)),
            new EntityJpaDetections.StronglyTypedKey(
                new StronglyTypedIdDetector.Detection(StronglyTypedIdDetector.Mode.EXPLICIT, null, WRAPPED_VALUE,
                    SchemaShapes.UUID),
                IdStrategyConfig.DEFAULT));
        final CompositeKeyClassGenerator enrollmentKey
            = new CompositeKeyClassGenerator(SchemaShapes.PACKAGE_NAME, ENROLLMENT,
                List.of(new CompositeKeyClassGenerator.KeyComponent(STUDENT_ID, SchemaShapes.UUID),
                    new CompositeKeyClassGenerator.KeyComponent(COURSE_CODE, SchemaShapes.STRING)),
                "schema-consistency-test");
        final EntityJpaDetections.CompositeKeyInfo composite = new EntityJpaDetections.CompositeKeyInfo(
            enrollmentKey.keyClassName(), enrollmentKey.generate(), List.of(STUDENT_ID, COURSE_CODE),
            List.of(new CompositeKeyClassGenerator.KeyComponent(STUDENT_ID, SchemaShapes.UUID),
                new CompositeKeyClassGenerator.KeyComponent(COURSE_CODE, SchemaShapes.STRING)));
        return schema.add(SchemaShapes.entity("Invoice", SchemaShapes.UUID, List.of(nameField())), SchemaShapes.plain())
            .add(SchemaShapes.entity(PAYMENT, SchemaShapes.LONG, List.of(nameField())),
                SchemaShapes.identifiedBy(sequenceOf(PAYMENT_SEQUENCE)))
            .add(SchemaShapes.entity("Ticket", SchemaShapes.LONG, List.of(nameField())), SchemaShapes.plain())
            .add(SchemaShapes.entity("Account", wrapper, List.of(nameField())), SchemaShapes.keyedBy(stronglyTyped))
            .add(SchemaShapes.entity(ENROLLMENT, enrollmentKey.keyClassName(),
                List.of(SchemaShapes.scalar("grade", TypeName.INT.box()))), SchemaShapes.keyedBy(composite));
    }

    private static GeneratedSchema relationships(final GeneratedSchema schema) {

        return schema
            .add(
                SchemaShapes.entity(COMPANY, SchemaShapes.UUID,
                    List.of(nameField(),
                        SchemaShapes.relationship(RelationshipDescriptor.Type.ONE_TO_MANY, "departments", DEPARTMENT,
                            COMPANY_FIELD),
                        SchemaShapes.relationship(RelationshipDescriptor.Type.MANY_TO_MANY, TAGS, "Tag", ""))),
                SchemaShapes.plain())
            .add(SchemaShapes.entity(DEPARTMENT, SchemaShapes.UUID,
                List.of(nameField(),
                    SchemaShapes.relationship(RelationshipDescriptor.Type.MANY_TO_ONE, COMPANY_FIELD, COMPANY, ""))),
                SchemaShapes.plain())
            .add(SchemaShapes.entity("Tag", SchemaShapes.UUID,
                List.of(nameField(),
                    SchemaShapes.relationship(RelationshipDescriptor.Type.MANY_TO_MANY, "companies", COMPANY, TAGS))),
                SchemaShapes.plain())
            .add(SchemaShapes.entity(PERSON, SchemaShapes.UUID,
                List.of(nameField(),
                    SchemaShapes.relationship(RelationshipDescriptor.Type.ONE_TO_ONE, PASSPORT_FIELD, PASSPORT, ""))),
                SchemaShapes.plain())
            .add(
                SchemaShapes.entity(PASSPORT, SchemaShapes.UUID,
                    List.of(SchemaShapes.scalar("number", SchemaShapes.STRING), SchemaShapes
                        .relationship(RelationshipDescriptor.Type.ONE_TO_ONE, "holder", PERSON, PASSPORT_FIELD))),
                SchemaShapes.plain());
    }

    private static GeneratedSchema collections(final GeneratedSchema schema) {

        return schema.add(profile(), SchemaShapes.detected(Map.of(ALIASES,
            new ElementCollectionDescriptor(ElementCollectionDescriptor.CollectionKind.LIST, SchemaShapes.STRING,
                false),
            ROLES,
            new ElementCollectionDescriptor(ElementCollectionDescriptor.CollectionKind.SET, SchemaShapes.STATUS, true)),
            Map.of(PREFERENCES, new JsonColumnDescriptor(true)), SchemaConfig.EMPTY));
    }

    private static EntityMetadata profile() {

        return SchemaShapes.entity("Profile", SchemaShapes.UUID,
            List.of(nameField(),
                SchemaShapes.scalar(ALIASES, ParameterizedTypeName.get(ClassName.get(List.class), SchemaShapes.STRING)),
                SchemaShapes.scalar(ROLES, ParameterizedTypeName.get(ClassName.get(Set.class), SchemaShapes.STATUS)),
                SchemaShapes.scalar(PREFERENCES,
                    ParameterizedTypeName.get(ClassName.get(Map.class), SchemaShapes.STRING, SchemaShapes.STRING))));
    }

    private static GeneratedSchema searchable(final GeneratedSchema schema) {

        final EntityMetadata note = SchemaShapes.entity("Note", SchemaShapes.UUID,
            List.of(nameField(), SchemaShapes.scalar(BIO, SchemaShapes.STRING)));
        final FakeSourceType source
            = FakeSourceType.withProperties(note.sourceTypeName().canonicalName(), SourceShape.RECORD,
                List.of(FakeSourceProperty.of(NAME, SchemaShapes.STRING.canonicalName()),
                    FakeSourceProperty.of(BIO, SchemaShapes.STRING.canonicalName())
                        .withAnnotation(FakeSourceAnnotation.of(SEARCHABLE_ANNOTATION))),
                List.of());
        return schema.add(note, SchemaShapes.detected(Map.of(), Map.of(), new SchemaConfig(List.of(), List.of(),
            List.of(), Map.of(), new SchemaConfig.FullTextSearchConfig(List.of(BIO)))), source);
    }

    private static GeneratedSchema hierarchies(final GeneratedSchema schema) {

        final EntityMetadata vehicle = SchemaShapes.root("Vehicle", SINGLE_TABLE, "vehicle_type", List.of(nameField()));
        final EntityMetadata animal = SchemaShapes.root("Animal", JOINED, "kind", List.of(nameField()));
        final EntityMetadata document = SchemaShapes.root("Document", TABLE_PER_CLASS, "", List.of(nameField()));
        return schema.add(vehicle, SchemaShapes.plain())
            .add(SchemaShapes.child("Car", vehicle, List.of(SchemaShapes.scalar("doors", TypeName.INT.box()))),
                SchemaShapes.plain())
            .add(animal, SchemaShapes.plain())
            .add(SchemaShapes.child("Dog", animal, List.of(SchemaShapes.scalar("breed", SchemaShapes.STRING))),
                SchemaShapes.plain())
            .add(document, SchemaShapes.plain())
            .add(SchemaShapes.child("Receipt", document,
                List.of(SchemaShapes.scalar("total", ClassName.get(BigDecimal.class)))), SchemaShapes.plain());
    }

    private static EntityMetadata employee() {

        return SchemaShapes.entity(EMPLOYEE_NAME, SchemaShapes.UUID,
            List.of(nameField(), SchemaShapes.inSecondaryTable(BIO, EMPLOYEE_DETAILS)),
            new PersistenceConfig(false, false, false, List.of(),
                List.of(new PersistenceConfig.SecondaryTableDefinition(EMPLOYEE_DETAILS, "employee_id")), false),
            PersistenceFlags.NONE);
    }

    private static IdStrategyConfig sequenceOf(final String sequence) {

        return new IdStrategyConfig("SEQUENCE", sequence, ALLOCATION_SIZE, "", false);
    }

    private static PropertyDescriptor nameField() {

        return SchemaShapes.scalar(NAME, SchemaShapes.STRING);
    }
}
