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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the tables {@link MigrationWriter} lays out: inheritance
 * hierarchies under each strategy, many-to-many join tables, collection
 * tables, backend column types, and the referential constraints that tie
 * them together. Each case asserts the complete emitted script, so a missing
 * column, a misplaced clause, or an extra table fails the test.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationTableLayoutTest {

    /** The mapping of a backend adding nothing beyond the declared columns. */
    private static final RelationalMapping NO_MAPPING = RelationalMapping.of(List.of(), List.of());

    /** The Flyway script directory prefix. */
    private static final String FLYWAY = MigrationWriter.FLYWAY_DIR + '/';

    /** The single-table strategy. */
    private static final String SINGLE_TABLE = "SINGLE_TABLE";

    /** The joined strategy. */
    private static final String JOINED = "JOINED";

    /** The table-per-class strategy. */
    private static final String TABLE_PER_CLASS = "TABLE_PER_CLASS";

    /** The inheritance root used by the vehicle hierarchies. */
    private static final String VEHICLE = "Vehicle";

    /** The subtype used by the vehicle hierarchies. */
    private static final String CAR = "Car";

    /** The Company entity simple name. */
    private static final String COMPANY = "Company";

    /** The company table's first script. */
    private static final String COMPANY_SCRIPT = FLYWAY + "V001__create_companys.sql";

    /** A company table holding only its key. */
    private static final String KEY_ONLY_COMPANY_TABLE = """
                                                         CREATE TABLE companys (
                                                           id uuid not null,
                                                           PRIMARY KEY (id)
                                                         );
                                                         """;

    /** The vehicles table the vehicle hierarchies share the shape of. */
    private static final String VEHICLE_SCRIPT = FLYWAY + "V001__create_vehicles.sql";

    /** The cars table of the vehicle hierarchies. */
    private static final String CAR_SCRIPT = FLYWAY + "V002__create_cars.sql";

    /** The vehicle root's own field. */
    private static final String MAKE = "make";

    /** The car subtype's own field. */
    private static final String DOORS = "doors";

    /** The entity identified by a wrapper type. */
    private static final String COUPON = "Coupon";

    /** The mapped superclass of the car hierarchy. */
    private static final String BASE = "Base";

    /** The company's distinct collection field. */
    private static final String TAGS = "tags";

    /** The company's document field. */
    private static final String PREFERENCES = "preferences";

    /** The root of the notification hierarchy. */
    private static final String NOTIFICATION = "Notification";

    /** The notifications table script. */
    private static final String NOTIFICATION_SCRIPT = FLYWAY + "V001__create_notifications.sql";

    /** The mapped-superclass strategy. */
    private static final String MAPPED_SUPERCLASS = "MAPPED_SUPERCLASS";

    /** The cars table script when it is the only table. */
    private static final String ONLY_CAR_SCRIPT = FLYWAY + "V001__create_cars.sql";

    /** The entity linked by the company's labels. */
    private static final String LABEL = "Label";

    /** The company's many-to-many relationship field. */
    private static final String LABELS = "labels";

    /** The label's scalar field. */
    private static final String TITLE = "title";

    /** The company-label join table script. */
    private static final String JOIN_SCRIPT = FLYWAY + "V002__create_company_label.sql";

    /** The constraints script following the company, join, and label tables. */
    private static final String JOIN_CONSTRAINTS_SCRIPT = FLYWAY + "V004__add_foreign_keys.sql";

    /** The company's collection field. */
    private static final String ALIASES = "aliases";

    /** The company-aliases collection table script. */
    private static final String ALIASES_SCRIPT = FLYWAY + "V002__create_company_aliases.sql";

    /** The constraints script following two tables. */
    private static final String THIRD_CONSTRAINTS_SCRIPT = FLYWAY + "V003__add_foreign_keys.sql";

    /** The column a company collection table references its owner by. */
    private static final String COMPANY_ID = "company_id";

    /** The SQL type of a collection's text element. */
    private static final String VARCHAR = "varchar";

    @Test
    void shouldFoldEverySubtypeIntoTheRootTableWhenStrategyIsSingleTable() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        add(writer, MigrationFixtures.root(NOTIFICATION, "subject", SINGLE_TABLE, "notification_type"));
        add(writer, MigrationFixtures.child("EmailNotification", "emailAddress", NOTIFICATION, SINGLE_TABLE));
        add(writer, MigrationFixtures.child("SmsNotification", "phoneNumber", NOTIFICATION, SINGLE_TABLE));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(NOTIFICATION_SCRIPT);
        assertThat(scripts.get(NOTIFICATION_SCRIPT)).isEqualTo("""
                                                               CREATE TABLE notifications (
                                                                 id uuid not null,
                                                                 notification_type varchar(31) not null,
                                                                 subject varchar not null,
                                                                 email_address varchar,
                                                                 phone_number varchar,
                                                                 PRIMARY KEY (id)
                                                               );
                                                               """);
    }

    @Test
    void shouldKeepSubtypeColumnsInOwnTableReferencingTheParentWhenStrategyIsJoined() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        add(writer, MigrationFixtures.root(VEHICLE, MAKE, JOINED, ""));
        add(writer, MigrationFixtures.child(CAR, DOORS, VEHICLE, JOINED));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(VEHICLE_SCRIPT, CAR_SCRIPT, THIRD_CONSTRAINTS_SCRIPT);
        assertThat(scripts.get(VEHICLE_SCRIPT)).isEqualTo("""
                                                          CREATE TABLE vehicles (
                                                            id uuid not null,
                                                            dtype varchar(31) not null,
                                                            make varchar not null,
                                                            PRIMARY KEY (id)
                                                          );
                                                          """);
        assertThat(scripts.get(CAR_SCRIPT)).isEqualTo("""
                                                      CREATE TABLE cars (
                                                        id uuid not null,
                                                        doors varchar not null,
                                                        PRIMARY KEY (id)
                                                      );
                                                      """);
        assertThat(scripts.get(THIRD_CONSTRAINTS_SCRIPT)).isEqualTo(
            """
            ALTER TABLE cars ADD CONSTRAINT fk_cars_id FOREIGN KEY (id) REFERENCES vehicles (id) ON DELETE CASCADE;
            """);
    }

    @Test
    void shouldRepeatInheritedColumnsWithoutDiscriminatorWhenStrategyIsTablePerClass() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        add(writer, MigrationFixtures.root(VEHICLE, MAKE, TABLE_PER_CLASS, ""));
        add(writer, MigrationFixtures.child(CAR, DOORS, VEHICLE, TABLE_PER_CLASS));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(VEHICLE_SCRIPT, CAR_SCRIPT);
        assertThat(scripts.get(VEHICLE_SCRIPT)).isEqualTo("""
                                                          CREATE TABLE vehicles (
                                                            id uuid not null,
                                                            make varchar not null,
                                                            PRIMARY KEY (id)
                                                          );
                                                          """);
        assertThat(scripts.get(CAR_SCRIPT)).isEqualTo("""
                                                      CREATE TABLE cars (
                                                        id uuid not null,
                                                        make varchar not null,
                                                        doors varchar not null,
                                                        PRIMARY KEY (id)
                                                      );
                                                      """);
    }

    @Test
    void shouldCreateNoTableForMappedSuperclassAndRepeatItsColumnsInSubtypes() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        add(writer, MigrationFixtures.root(BASE, "createdBy", MAPPED_SUPERCLASS, ""));
        add(writer, MigrationFixtures.child(CAR, DOORS, BASE, MAPPED_SUPERCLASS));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(ONLY_CAR_SCRIPT);
        assertThat(scripts.get(ONLY_CAR_SCRIPT)).isEqualTo("""
                                                           CREATE TABLE cars (
                                                             id uuid not null,
                                                             created_by varchar not null,
                                                             doors varchar not null,
                                                             PRIMARY KEY (id)
                                                           );
                                                           """);
    }

    @Test
    void shouldReferenceBothSidesWithCascadingForeignKeysWhenJoinTableIsGenerated() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        registerCompanyLabels(registrar);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        final Map<String, String> scripts = environment.recorded().writtenResources();
        assertThat(scripts).containsOnlyKeys(COMPANY_SCRIPT, JOIN_SCRIPT, FLYWAY + "V003__create_labels.sql",
            JOIN_CONSTRAINTS_SCRIPT);
        assertThat(scripts.get(JOIN_SCRIPT))
            .isEqualTo("""
                       CREATE TABLE company_label (
                         company_id uuid not null,
                         label_id uuid not null,
                         PRIMARY KEY (company_id, label_id)
                       );
                       CREATE INDEX idx_company_label_label_id ON company_label (label_id);
                       """);
        assertThat(scripts.get(JOIN_CONSTRAINTS_SCRIPT))
            .isEqualTo("""
                       ALTER TABLE company_label ADD CONSTRAINT fk_company_label_company_id FOREIGN KEY (company_id) \
                       REFERENCES companys (id) ON DELETE CASCADE;
                       ALTER TABLE company_label ADD CONSTRAINT fk_company_label_label_id FOREIGN KEY (label_id) \
                       REFERENCES labels (id) ON DELETE CASCADE;
                       """);
    }

    @Test
    void shouldMoveValueCollectionToItsOwnTableWhenBackendKeepsItThere() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(COMPANY, ALIASES), MigrationDirective.defaults(), aliasesMapping());

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts.get(COMPANY_SCRIPT)).isEqualTo(KEY_ONLY_COMPANY_TABLE);
        assertThat(scripts.get(ALIASES_SCRIPT)).isEqualTo("""
                                                          CREATE TABLE company_aliases (
                                                            company_id uuid not null,
                                                            aliase varchar not null,
                                                            aliases_order integer not null,
                                                            PRIMARY KEY (company_id, aliases_order)
                                                          );
                                                          """);
        assertThat(scripts.get(THIRD_CONSTRAINTS_SCRIPT)).isEqualTo(
            """
            ALTER TABLE company_aliases ADD CONSTRAINT fk_company_aliases_company_id FOREIGN KEY (company_id) \
            REFERENCES companys (id) ON DELETE CASCADE;
            """);
    }

    @Test
    void shouldKeyDistinctValueCollectionByOwnerAndValueWhenUnordered() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        final RelationalMapping mapping
            = new RelationalMapping(List.of(), List.of(), Map.of(), List.of(new RelationalMapping.ValueCollection(TAGS,
                "company_tags", COMPANY_ID, new SpecialColumn("tag", VARCHAR, false), "", true)), List.of());
        writer.addEntity(MigrationFixtures.entity(COMPANY, TAGS), MigrationDirective.defaults(), mapping);

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts.get(FLYWAY + "V002__create_company_tags.sql")).isEqualTo("""
                                                                                    CREATE TABLE company_tags (
                                                                                      company_id uuid not null,
                                                                                      tag varchar not null,
                                                                                      PRIMARY KEY (company_id, tag)
                                                                                    );
                                                                                    """);
    }

    @Test
    void shouldUseBackendColumnTypeWhenMappingOverridesIt() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        final RelationalMapping mapping
            = new RelationalMapping(List.of(), List.of(), Map.of(PREFERENCES, "jsonb"), List.of(), List.of());
        writer.addEntity(MigrationFixtures.entity(COMPANY, PREFERENCES), MigrationDirective.defaults(), mapping);

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts.get(COMPANY_SCRIPT)).isEqualTo("""
                                                          CREATE TABLE companys (
                                                            id uuid not null,
                                                            preferences jsonb not null,
                                                            PRIMARY KEY (id)
                                                          );
                                                          """);
    }

    @Test
    void shouldAddForeignKeysInLastChangesetWhenProviderIsLiquibase() {

        // Arrange
        final MigrationRegistrar registrar
            = MigrationRegistrar.forOptions(Map.of(MigrationRegistrar.PROVIDER_OPTION, "liquibase"));
        registerCompanyLabels(registrar);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded()
            .writtenResources()
            .get(MigrationWriter.LIQUIBASE_DIR + '/' + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME))
            .endsWith("""
                      --changeset ultima-nexus:labels
                      CREATE TABLE labels (
                        id uuid not null,
                        title varchar not null,
                        PRIMARY KEY (id)
                      );

                      --changeset ultima-nexus:add_foreign_keys
                      ALTER TABLE company_label ADD CONSTRAINT fk_company_label_company_id FOREIGN KEY (company_id) \
                      REFERENCES companys (id) ON DELETE CASCADE;
                      ALTER TABLE company_label ADD CONSTRAINT fk_company_label_label_id FOREIGN KEY (label_id) \
                      REFERENCES labels (id) ON DELETE CASCADE;
                      """);
    }

    @Test
    void shouldNotReusePinnedVersionWhenTableIsGeneratedAlongsideTheEntity() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(COMPANY, ALIASES),
            new MigrationDirective(true, null, "010", "", List.of(), List.of()), aliasesMapping());

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(FLYWAY + "V010__create_companys.sql", ALIASES_SCRIPT,
            THIRD_CONSTRAINTS_SCRIPT);
    }

    @Test
    void shouldStoreWrappedKeyAsItsValueColumnAndReferenceItThereWhenBackendDeclaresTheKey() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.keyedBy(COUPON, "code", ClassName.get("com.example", "CouponIdEmbeddable")),
            MigrationDirective.defaults(),
            RelationalMapping.of(List.of(), List.of(new SpecialColumn("coupon_key", "uuid", false))));
        add(writer, MigrationFixtures.referencing("Voucher", "coupon", COUPON));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts.get(FLYWAY + "V001__create_coupons.sql")).isEqualTo("""
                                                                               CREATE TABLE coupons (
                                                                                 coupon_key uuid not null,
                                                                                 code varchar not null,
                                                                                 PRIMARY KEY (coupon_key)
                                                                               );
                                                                               """);
        assertThat(scripts.get(FLYWAY + "V002__create_vouchers.sql"))
            .isEqualTo("""
                       CREATE TABLE vouchers (
                         id uuid not null,
                         coupon_id uuid not null,
                         PRIMARY KEY (id)
                       );
                       CREATE INDEX idx_vouchers_coupon_id ON vouchers (coupon_id);
                       """);
        assertThat(scripts.get(THIRD_CONSTRAINTS_SCRIPT))
            .isEqualTo("""
                       ALTER TABLE vouchers ADD CONSTRAINT fk_vouchers_coupon_id FOREIGN KEY (coupon_id) \
                       REFERENCES coupons (coupon_key) ON DELETE RESTRICT;
                       """);
    }

    private static void registerCompanyLabels(final MigrationRegistrar registrar) {

        registrar.register(MigrationFixtures.owningManyToMany(COMPANY, LABELS, LABEL), anyType(), NO_MAPPING);
        registrar.register(MigrationFixtures.entity(LABEL, TITLE), anyType(), NO_MAPPING);
    }

    private static RelationalMapping aliasesMapping() {

        return new RelationalMapping(List.of(), List.of(), Map.of(),
            List.of(new RelationalMapping.ValueCollection(ALIASES, "company_aliases", COMPANY_ID,
                new SpecialColumn("aliase", VARCHAR, false), "aliases_order", false)),
            List.of());
    }

    private static void add(final MigrationWriter writer, final EntityMetadata entity) {

        writer.addEntity(entity, MigrationDirective.defaults(), NO_MAPPING);
    }

    private static Map<String, String> write(final MigrationWriter writer) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        writer.writeIfNotEmpty(environment);
        return environment.recorded().writtenResources();
    }

    private static SourceType anyType() {

        return FakeSourceType.of("com.example.Company", SourceShape.RECORD, List.of(), List.of());
    }
}
