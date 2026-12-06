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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Convert;

import org.hibernate.annotations.Formula;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.Check;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Id;
import dev.daymor.ultimanexus.jvm.annotation.InSecondaryTable;
import dev.daymor.ultimanexus.jvm.annotation.Indexed;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Schema;
import dev.daymor.ultimanexus.jvm.annotation.Searchable;
import dev.daymor.ultimanexus.jvm.annotation.SecondaryTableRef;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.crypto.EncryptedStringConverter;

/**
 * Showcase of the finer-grained
 * {@link GenerateStack#operations()} customization plus
 * {@link EntityConfig} string options (custom table name,
 * entity suffix) that complement the all-in-one
 * {@link SpringRestApi} demo.
 *
 * <p>
 * The {@link Country} record opts into a read-only CRUD subset
 * ({@link CrudOperation#FIND_BY_ID} and
 * {@link CrudOperation#EXISTS_BY_ID} only), producing a controller
 * with only {@code GET /countries/{id}} and
 * {@code GET /countries/{id}/exists} endpoints. The
 * {@link EntityConfig} attributes override the auto-derived
 * database table name and generated class suffix.
 * </p>
 *
 * <p>
 * The {@link AuditLog} record demonstrates a full-CRUD path with a
 * custom REST path prefix while using a non-default table name.
 * </p>
 *
 * <p>
 * The {@link AccountProfile} record demonstrates the
 * {@code @Persistence} annotation — specifically the Hibernate
 * dynamic-SQL tuning knobs ({@code dynamicInsert},
 * {@code dynamicUpdate}). Useful for wide tables with many
 * optional columns.
 * </p>
 *
 * <p>
 * The {@link Currency} record demonstrates
 * {@code @Persistence(immutable = true)} — Hibernate's
 * {@code @Immutable} is emitted on the generated entity (skipping
 * dirty checking) and write operations are automatically filtered
 * from the CRUD surface. Ideal for reference/lookup data that
 * never mutates after initial load.
 * </p>
 *
 * <p>
 * The {@link Announcement} record demonstrates
 * {@code @Persistence(listeners = ...)} — a JPA
 * {@code @EntityListeners} is emitted on the generated entity,
 * wiring a user-supplied listener ({@link NormalizingListener})
 * into the entity lifecycle. Listeners are invoked in the order
 * declared in the array, before any callbacks defined on the
 * entity itself.
 * </p>
 *
 * {@snippet :
 * // Generated for Country:
 * // CountryRecord (JPA entity, table "country_ref")
 * // CountryRepository (FIND_BY_ID + EXISTS_BY_ID only)
 * // CountryOutputPort
 * // CountryService
 * // CountryInputAdapter
 * // CountryController (GET /countries/{id} only)
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class Tier1Showcase {

    private Tier1Showcase() {

        // Not instantiable
    }

    /**
     * Read-only reference data: a country identified by its
     * ISO code. The CRUD stack is generated with only the read
     * operations, and the database table name is overridden via
     * {@link EntityConfig#tableName()}.
     *
     * @param id   the unique identifier
     * @param code the ISO 3166-1 alpha-2 country code
     * @param name the country name
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/countries", operations = {
        CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID
    }, entity = @EntityConfig(tableName = "country_ref"))
    public record Country(@Nullable UUID id, String code, String name) {}

    /**
     * Append-only audit log entry. Uses a custom table name and
     * excludes {@link CrudOperation#UPDATE_BY_ID} /
     * {@link CrudOperation#PATCH_BY_ID} /
     * {@link CrudOperation#DELETE_BY_ID} to model the append-only
     * semantics at the API level.
     *
     * @param id      the unique identifier
     * @param actor   who performed the action
     * @param action  the action name
     * @param details free-form description
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/audit-logs", operations = {
        CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID
    }, entity = @EntityConfig(tableName = "audit_log"))
    public record AuditLog(@Nullable UUID id, String actor, String action, @Nullable String details) {}

    /**
     * Notification with a TSID identifier. TSIDs are 64-bit
     * time-sorted identifiers stored as {@code Long}, offering
     * half the storage of UUID with time-ordered index
     * performance. Requires {@code hypersistence-utils} on the
     * classpath.
     *
     * @param id      the TSID identifier
     * @param channel the notification channel
     * @param message the notification message
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/notifications")
    @Id(strategy = "TSID")
    public record Notification(@Nullable Long id, String channel, String message) {}

    /**
     * Payment with a SEQUENCE-based identifier, a business key on
     * {@code reference}, and field-level schema hints: index on
     * {@code status} and a column-level {@code CHECK} constraint
     * on {@code amount}. The {@link BusinessKey} marker maps to
     * Hibernate's {@code @NaturalId} and auto-emits a
     * {@code @Column(unique = true)} on the column — no
     * column-name strings to maintain.
     *
     * @param id        the sequence-generated identifier
     * @param reference the external payment reference (business
     *                  key)
     * @param amount    the payment amount (must be positive)
     * @param status    the payment status
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/payments")
    @Id(strategy = "SEQUENCE", sequence = "payment_seq")
    public record Payment(
        @Nullable Long id, @BusinessKey String reference, @Check("amount > 0") BigDecimal amount,
        @Indexed String status) {}

    /**
     * Wide-row entity using Hibernate's dynamic SQL generation for
     * inserts and updates — a focused showcase of
     * {@code @Persistence(dynamicInsert, dynamicUpdate)}.
     *
     * <p>
     * With dynamic SQL enabled, Hibernate emits {@code INSERT}s
     * that skip columns left {@code null} and {@code UPDATE}s that
     * include only modified columns. Suitable for wide tables
     * with many optional columns where narrow updates matter
     * (analytics, form drafts, user profiles with sparse
     * attributes). Not a blanket optimization — it disables
     * Hibernate's cached SQL-template reuse, so for write-heavy
     * workloads on tables with a few always-dirty fields (like a
     * {@code lastModifiedAt} auditing column), benefits shrink.
     * </p>
     *
     * <p>
     * Pairs cleanly with JPA {@code @Version} for optimistic
     * locking — the version column always participates in the
     * {@code WHERE} clause regardless of which columns the
     * dynamic {@code UPDATE} writes. For legacy tables without a
     * version column, the Hibernate-specific
     * {@code @OptimisticLocking(OptimisticLockType.DIRTY)} is the
     * version-less pairing (not shown here).
     * </p>
     *
     * @param id          the generated identifier
     * @param title       the profile title
     * @param displayName the optional display name (often null)
     * @param bio         the optional biography (often null)
     * @param avatarUrl   the optional avatar URL (often null)
     * @param timezone    the optional timezone (often null)
     * @param locale      the optional locale (often null)
     */
    @GenerateEntity
    @Persistence(dynamicInsert = true, dynamicUpdate = true)
    public record AccountProfile(
        @Nullable UUID id, String title, @Nullable String displayName, @Nullable String bio, @Nullable String avatarUrl,
        @Nullable String timezone, @Nullable String locale) {}

    /**
     * Read-only currency reference data. {@code @Persistence(immutable = true)}
     * emits Hibernate's {@code @Immutable} on the generated entity
     * — dirty checking is skipped, which is a significant
     * performance win for read-heavy reference data. The CRUD
     * surface is automatically narrowed: only {@code GET}
     * endpoints are generated; {@code POST} / {@code PUT} /
     * {@code PATCH} / {@code DELETE} are filtered out because
     * Hibernate refuses updates on {@code @Immutable} entities.
     *
     * <p>
     * Pairs naturally with Hibernate's {@code READ_ONLY}
     * second-level-cache concurrency strategy — immutable entities
     * can't serve stale data, so caching is lossless.
     * </p>
     *
     * <p>
     * Do not pair with {@code @Version} — optimistic locking depends
     * on version increments on update, and {@code @Immutable} stops
     * those updates from happening.
     * </p>
     *
     * @param id   the unique identifier
     * @param code the ISO 4217 currency code (e.g. USD, EUR)
     * @param name the currency name
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/currencies", entity = @EntityConfig(tableName = "currency_ref"))
    @Persistence(immutable = true)
    public record Currency(@Nullable UUID id, String code, String name) {}

    /**
     * Announcement with a user-supplied JPA entity listener. The
     * listener runs {@code @PrePersist} / {@code @PreUpdate}
     * normalisation logic that would otherwise have to be repeated
     * inside every entity — moving it out keeps the record a clean
     * POJO and makes the listener unit-testable without a database.
     *
     * <p>
     * Execution order when multiple listeners are declared:
     * array order is preserved. When the entity is also
     * {@code auditable = true}, the framework merges the auditing
     * listener into the same {@code @EntityListeners} with user
     * listeners first — so auditing observes the final state after
     * user-side normalisation.
     * </p>
     *
     * @param id    the unique identifier
     * @param title the announcement title
     * @param body  the announcement body
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/announcements")
    @Persistence(listeners = NormalizingListener.class)
    public record Announcement(@Nullable UUID id, String title, String body) {}

    /**
     * Taxpayer record with a field-level-encrypted national
     * identifier. The {@code ssn} record component is annotated
     * with the standard JPA {@link Convert} pointing at
     * {@link EncryptedStringConverter} (shipped by the
     * {@code infrastructure/spring/spring-crypto} module).
     *
     * <p>
     * The annotation processor honours {@code @Convert} as a
     * passthrough (task 1.18) — it's emitted verbatim on the
     * generated {@code TaxpayerEntity} field, so Hibernate runs
     * the converter on every read / write. The column stored in
     * the database contains AES-GCM ciphertext (IV-prefixed,
     * Base64); plaintext never touches the DB.
     * </p>
     *
     * <p>
     * The encryption key must be configured at startup through
     * {@code ultima-nexus.crypto.key} (Base64 AES-128/192/256).
     * Source it from Vault, AWS Secrets Manager, or an equivalent
     * secret store — <strong>never hardcode it</strong>.
     * </p>
     *
     * @param id   the unique identifier
     * @param name the taxpayer name (plaintext)
     * @param ssn  the social-security number (encrypted at rest)
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/taxpayers")
    public record Taxpayer(
        @Nullable UUID id, String name, @Convert(converter = EncryptedStringConverter.class) @Nullable String ssn) {}

    /**
     * Invoice with a Hibernate {@code @Formula}-backed derived
     * column. The {@code total} component is not stored in the
     * database — Hibernate appends the SQL expression
     * {@code subtotal + tax} to every {@code SELECT} and binds the
     * computed value to the entity attribute. The framework
     * passes {@code @Formula} through verbatim and suppresses the
     * usual {@code @Column} inference so the generated entity is
     * exactly what a developer would hand-author (task 1.19).
     *
     * <p>
     * Use {@code @Formula} for lightweight derived values that
     * belong to the read model — totals, flags computed from other
     * columns, denormalised lookups via sub-selects. Because the
     * expression is raw SQL, portability across dialects is the
     * user's responsibility; PostgreSQL (the framework's reference
     * dialect) supports the syntax above without change. For
     * values that must be written back, prefer
     * {@code @ColumnTransformer}; for DB-generated
     * {@code GENERATED ALWAYS} columns, prefer Hibernate's
     * {@code @GeneratedColumn}.
     * </p>
     *
     * @param id       the unique identifier
     * @param subtotal the line-items subtotal in minor units
     * @param tax      the tax amount in minor units
     * @param total    the computed total (read-only, derived at SELECT)
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/invoices", operations = {
        CrudOperation.FIND_BY_ID, CrudOperation.SAVE
    })
    public record Invoice(
        @Nullable UUID id, int subtotal, int tax, @Formula("subtotal + tax") @Nullable Integer total) {}

    /**
     * Legacy-style entity whose data lives across two physical
     * tables — the canonical use case for JPA's
     * {@code @SecondaryTable}. The primary table
     * {@code legacy_employee} holds the identity and commonly-read
     * columns (name); a secondary table
     * {@code legacy_employee_details} holds the wider, less-read
     * columns (bio, avatar URL), linked by a shared primary key.
     *
     * <p>
     * This is {@code @GenerateEntity} rather than
     * {@code @GenerateStack} — the showcase exists to illustrate
     * the DDL shape the framework emits, not to wire a live CRUD
     * endpoint against a split schema the example project does not
     * provision in Flyway. In real integrations the entity lives
     * inside an existing legacy schema that ships the tables
     * separately.
     * </p>
     *
     * <p>
     * The framework emits:
     * </p>
     * <ul>
     * <li>on the class:
     * {@code @SecondaryTable(name = "legacy_employee_details",
     * pkJoinColumns = @PrimaryKeyJoinColumn(name = "employee_id"))}</li>
     * <li>on {@code bio} and {@code avatarUrl}:
     * {@code @Column(table = "legacy_employee_details")}</li>
     * <li>no annotation on {@code name} — it stays in the primary
     * {@code legacy_employee} table</li>
     * </ul>
     *
     * @param id        the unique identifier
     * @param name      the employee name (primary table)
     * @param bio       the free-form bio (secondary table)
     * @param avatarUrl the optional avatar URL (secondary table)
     */
    @GenerateEntity
    @Persistence(secondaryTables = @SecondaryTableRef(name = "legacy_employee_details", pkJoinColumn = "employee_id"))
    public record LegacyEmployee(
        @Nullable UUID id, String name, @InSecondaryTable("legacy_employee_details") @Nullable String bio,
        @InSecondaryTable("legacy_employee_details") @Nullable String avatarUrl) {}

    /**
     * Soft-deletable draft marked as restorable.
     *
     * <p>
     * The entity combines {@code @EntityConfig(softDelete = true)} —
     * which maps to Hibernate's {@code @SoftDelete} so deletion only
     * flips the {@code deleted} column — with
     * {@code @Persistence(restorable = true)}. The {@code restorable}
     * flag declares user intent that soft-deleted rows may be
     * restored later; the framework records the intent on the
     * resolved persistence config and validates at compile time that
     * {@code restorable = true} is paired with
     * {@code softDelete = true} (otherwise the processor emits a
     * compile-time error, since a hard-deleted row can never be
     * restored).
     * </p>
     *
     * @param id      the unique identifier
     * @param title   the draft title
     * @param content the draft content
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/drafts", entity = @EntityConfig(softDelete = true))
    @Persistence(restorable = true)
    public record Draft(@Nullable UUID id, String title, @Nullable String content) {}

    /**
     * Showcases {@code @Schema(searchable = ...)} — PostgreSQL
     * full-text search exposed as a typed-record filter and a
     * {@code _searchRank}-aware sort key.
     *
     * <p>
     * The generated entity carries an extra {@code search_vector}
     * column declared as
     * {@code tsvector GENERATED ALWAYS AS (to_tsvector('english',
     * coalesce(title, '') || ' ' || coalesce(body, ''))) STORED}
     * mapped with {@code insertable = false} and
     * {@code updatable = false} — PostgreSQL maintains its value.
     * The matching {@code GIN} index is created at runtime by the
     * framework's Hibernate contributor in
     * {@code spring-data-filter}.
     * </p>
     *
     * <p>
     * With {@code @Queryable(filterable = true)} present, the
     * generated {@code SearchableArticleFilterRequest} record
     * exposes a {@code searchVectorMatches} component that binds
     * to the {@code MATCHES} operator. Wire form:
     * {@code GET /searchable-articles?searchVectorMatches=rocket}.
     * Add {@code &sort=_searchRank,desc} to order results by
     * relevance.
     * </p>
     *
     * @param id    the unique identifier
     * @param title the article title
     * @param body  the article body
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/searchable-articles")
    @Queryable(filterable = true)
    @Schema(searchable = {
        "title", "body"
    })
    @GenerateTests
    public record SearchableArticle(@Nullable UUID id, String title, String body) {}

    /**
     * String-safe alternative to {@link SearchableArticle} —
     * marks each searchable field directly with
     * {@code @Searchable} so no record-component names are
     * repeated as strings.
     *
     * <p>
     * Output is equivalent to {@link SearchableArticle}: a
     * {@code tsvector} column, a runtime-emitted {@code GIN}
     * index, a read-only {@code getSearchVector()} getter, and
     * the {@code searchVectorMatches} component on the generated
     * filter record. Combine with {@code @Schema(searchable = ...)}
     * when you want both paths — the two lists are merged
     * (type-level first, field-level appended, duplicates
     * removed).
     * </p>
     *
     * @param id    the unique identifier
     * @param title the article title
     * @param body  the article body
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(path = "/tagged-articles")
    @Queryable(filterable = true)
    @GenerateTests
    public record TaggedArticle(@Nullable UUID id, @Searchable String title, @Searchable String body) {}
}
