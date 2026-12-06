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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.ApiInfo;
import dev.daymor.ultimanexus.jvm.annotation.ApiMeta;
import dev.daymor.ultimanexus.jvm.annotation.ApiSecurity;
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.Cached;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Groupable;
import dev.daymor.ultimanexus.jvm.annotation.InheritanceConfig;
import dev.daymor.ultimanexus.jvm.annotation.InheritanceStrategy;
import dev.daymor.ultimanexus.jvm.annotation.LogLevel;
import dev.daymor.ultimanexus.jvm.annotation.Logged;
import dev.daymor.ultimanexus.jvm.annotation.LoggedOperation;
import dev.daymor.ultimanexus.jvm.annotation.Observed;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.annotation.Patch;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.ValueObject;

/**
 * Complete REST API demonstrating every framework feature.
 *
 * <p>
 * Entity inner records are processed by
 * {@code @GenerateApplication}. Value types ({@link Address},
 * {@link CompanyStatus}) are separate files — the processor
 * skips inner types without an {@code id} field.
 * </p>
 *
 * <p>
 * Features demonstrated:
 * </p>
 * <ul>
 * <li><b>Company</b>: enum, non-nullable column, versioning,
 * auditing, soft delete, auto-detected embeddable,
 * {@code @ManyToMany} to Tag with link/unlink endpoints.</li>
 * <li><b>Tag</b>: simple label entity for
 * {@code @ManyToMany} demonstration.</li>
 * <li><b>Department</b>: {@code @ManyToOne} relationship to
 * Company with {@code @Relationship(find, count)}
 * for paginated finder and count query.</li>
 * <li><b>Employee</b>: {@code @ValueObject} grouped fields,
 * {@code @ManyToOne} to Department with
 * {@code @Relationship(find, exists)}.</li>
 * <li><b>Vehicle / Car / Truck</b>: JPA single-table
 * inheritance with {@code parent} attribute.</li>
 * </ul>
 *
 * {@snippet :
 * // Generates for each entity:
 * // Entity, Repository, OutputPort, Service,
 * // InputAdapter, Controller
 * // Plus: SpringRestApiApplication
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ApiInfo(
    title = "Ultima Nexus Annotation Example API",
    description = "End-to-end CRUD surface exercising every framework feature.",
    version = "0.7.0",
    contact = @ApiInfo.Contact(name = "Ultima Nexus Team", email = "api@example.com"),
    license = @ApiInfo.License(name = "Apache-2.0", url = "https://www.apache.org/licenses/LICENSE-2.0"),
    servers = "https://annotation-example.test")
@ApiSecurity(schemes = {
    ApiSecurity.Scheme.BEARER_JWT, ApiSecurity.Scheme.API_KEY_HEADER
})
@GenerateApplication(@EntityConfig(versioned = true, auditable = true, softDelete = true))
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
@SuppressWarnings("PMD.ExcessiveImports")
public final class SpringRestApi {

    private SpringRestApi() {

        // Not instantiable
    }

    /**
     * Company with enum, embeddable, versioning, auditing,
     * soft delete, an indexed value-collection of aliases, and
     * {@code @ManyToMany} tags.
     *
     * <p>
     * The {@code tags} field uses
     * {@code @Relationship(type = MANY_TO_MANY, link = true,
     * findLinked = true)} to generate an intermediate entity
     * ({@code CompanyTagEntity}) with {@code @EmbeddedId}, a
     * join repository, and link/unlink/findLinked endpoints:
     * </p>
     * <ul>
     * <li>{@code PUT /companies/{id}/tags/{tagId}} — link</li>
     * <li>{@code DELETE /companies/{id}/tags/{tagId}} —
     * unlink</li>
     * <li>{@code GET /companies/{id}/tags} — find linked</li>
     * <li>{@code GET /companies/{id}/tags/count} — count</li>
     * <li>{@code GET /companies/{id}/tags/exists} —
     * exists</li>
     * </ul>
     *
     * <p>
     * The {@code aliases} field is auto-detected as
     * {@code @ElementCollection List<String>} and ordered via
     * {@code @OrderColumn} so that indexed
     * {@code application/json-patch+json} operations
     * ({@code add /aliases/-}, {@code replace /aliases/0},
     * {@code remove /aliases/2}) preserve element positions
     * deterministically across save / load cycles.
     * </p>
     *
     * <p>
     * The {@code @Patch} annotation accepts all three wire
     * formats: legacy partial-DTO merge, RFC 7396 JSON Merge
     * Patch (with deletion semantics for {@code null}-valued
     * fields), and RFC 6902 JSON Patch (with
     * {@code op:test} preconditions and indexed array ops on
     * {@code aliases}).
     * </p>
     *
     * @param id         the unique identifier
     * @param name       the company name (non-nullable)
     * @param status     the operational status (enum)
     * @param address    the postal address (auto-embeddable)
     * @param aliases    the ordered alternate names for the
     *                   company (auto-element-collection)
     * @param categories the unordered category labels for the
     *                   company (auto-element-collection of
     *                   {@code Set<String>}; PATCH supported only
     *                   via JSON Merge Patch wholesale-replace
     *                   because sets have no positional semantics)
     * @param tags       the company tags (ManyToMany)
     */
    @Queryable(filterable = true, count = true, aggregate = true)
    @Observed
    @Logged(level = LogLevel.INFO, arguments = true, operations = {
        LoggedOperation.SAVE, LoggedOperation.DELETE_BY_ID
    })
    @Patch(allowed = {
        PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH
    })
    @Bulk(operations = {
        BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID, BulkOperation.UPDATE_FILTERED,
        BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED
    })
    @GenerateTests(performance = true)
    public record Company(@Nullable UUID id, @Filter(operators = {
        Operator.EQ, Operator.LIKE, Operator.STARTS_WITH
        }) String name, @Groupable CompanyStatus status, @Nullable Address address, @Nullable List<String> aliases,
        @Nullable Set<String> categories,
        @Filter(traversable = true) @Relationship(type = RelationshipType.MANY_TO_MANY, patchable = true, generate = {
            RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT, RelationshipFeature.EXISTS
        }) @Nullable Set<Tag> tags){

        /**
         * Renames the company — a self-mutation business action that
         * returns a copy carrying {@code newName} with every other
         * field preserved.
         *
         * @param  newName the replacement company name.
         * @return         a company carrying {@code newName}.
         */
        @Action
        public Company rename(final String newName) {

            return new Company(id, newName, status, address, aliases, categories, tags);
        }
    }

    /**
     * Tag for categorizing companies (ManyToMany target).
     *
     * <p>
     * {@code @Cached} opts the entity into both the JPA L2
     * cache and the Spring application cache with framework
     * defaults (10m TTL, cache-stampede protection on by-id
     * reads, every CRUD operation cached). Because tag labels
     * are read-heavy and write-rare reference data, the cache
     * is a near-perfect fit: every {@code findById} hit
     * short-circuits the DB round-trip, and writes evict the
     * by-id region keyed on the affected identifier.
     * </p>
     *
     * @param id    the unique identifier
     * @param label the tag label (non-nullable)
     */
    @ApiMeta(
        summary = "Manage tags",
        description = "Free-form labels attached to companies.",
        tags = "Tagging",
        idempotent = true,
        deprecated = true,
        deprecatedSince = "2026-06-01",
        sunsetAt = "2026-12-31",
        replacedBy = "https://annotation-example.test/v2/tags",
        produces = {
            "application/vnd.api+json", "application/json"
        },
        consumes = {
            "application/vnd.api+json", "application/json"
        })
    @Cached
    @GenerateTests
    public record Tag(@Nullable UUID id, String label) {}

    /**
     * Department with {@code @ManyToOne} relationship to Company.
     *
     * <p>
     * The {@code company} field is auto-detected as a
     * {@code @ManyToOne} relationship because {@code Company}
     * is annotated via {@code @GenerateApplication}. The
     * generated entity will include
     * {@code @ManyToOne(fetch = LAZY)} and
     * {@code @JoinColumn(name = "company_id")}.
     * </p>
     *
     * <p>
     * {@code FIND} on a singular relationship auto-registers the
     * {@code <relationship>.id} filter path on the hosting
     * entity's {@code FilterRequest}, so callers can filter
     * {@code GET /departments?company.id=<id>} and (with
     * {@code @Queryable(count = true)}) count via
     * {@code GET /departments/count?company.id=<id>}.
     * {@code SUB_RESOURCE} additionally exposes the parent-scoped
     * sub-resource controller {@code GET /companies/{id}/departments}
     * (paginated listing) and {@code POST /companies/{id}/departments}
     * (create under parent).
     * </p>
     *
     * @param id      the unique identifier
     * @param title   the department title (non-nullable)
     * @param company the owning company (auto-detected
     *                ManyToOne)
     */
    @Queryable(filterable = true, count = true)
    @GenerateTests
    public record Department(@Nullable UUID id, String title, @Filter(traversable = true) @Relationship(generate = {
        RelationshipFeature.FIND, RelationshipFeature.SUB_RESOURCE
        }) @Nullable Company company){
    }

    /**
     * Employee with {@code @ValueObject} grouped contact info and
     * {@code @ManyToOne} relationship to Department.
     *
     * <p>
     * The {@code department} field is auto-detected as a
     * {@code @ManyToOne} relationship because {@code Department}
     * is annotated via {@code @GenerateApplication}. This creates
     * a relationship chain: Company &rarr; Department &rarr;
     * Employee.
     * </p>
     *
     * <p>
     * {@code FIND} on the singular relationship auto-registers the
     * {@code department.id} filter path on the employee's
     * {@code FilterRequest}; existence checks are answered by
     * {@code GET /employees/count?department.id=<id>} returning
     * {@code 0} or a positive number.
     * </p>
     *
     * @param id         the unique identifier
     * @param firstName  the first name (non-nullable)
     * @param lastName   the last name (non-nullable)
     * @param email      grouped into ContactInfo
     * @param phone      grouped into ContactInfo
     * @param department the owning department (auto-detected
     *                   ManyToOne)
     */
    @Queryable(filterable = true, count = true)
    @ValueObject(value = "ContactInfo", fieldAnnotations = Nullable.class)
    @GenerateTests
    public record Employee(
        @Nullable UUID id, String firstName, String lastName, @ValueObject("ContactInfo") @Nullable String email,
        @ValueObject("ContactInfo") @Nullable String phone,
        @Relationship(generate = RelationshipFeature.FIND) @Nullable Department department) {}

    /**
     * Vehicle parent (single-table inheritance).
     *
     * @param id   the unique identifier
     * @param make the manufacturer (non-nullable)
     */
    @GenerateStack(
        entity = @EntityConfig(inheritance = @InheritanceConfig(strategy = InheritanceStrategy.SINGLE_TABLE)))
    @GenerateTests
    public record Vehicle(@Nullable UUID id, String make) {}

    /**
     * Car child extending Vehicle.
     *
     * @param id    the unique identifier (inherited)
     * @param make  the manufacturer (inherited)
     * @param doors the number of doors
     */
    @GenerateStack(
        entity = @EntityConfig(inheritance = @InheritanceConfig(discriminatorValue = "CAR", parent = Vehicle.class)))
    @GenerateTests
    public record Car(@Nullable UUID id, @Nullable String make, int doors) {}

    /**
     * Truck child extending Vehicle.
     *
     * @param id      the unique identifier (inherited)
     * @param make    the manufacturer (inherited)
     * @param payload the payload capacity in kg
     */
    @GenerateStack(
        entity = @EntityConfig(inheritance = @InheritanceConfig(discriminatorValue = "TRUCK", parent = Vehicle.class)))
    @GenerateTests
    public record Truck(@Nullable UUID id, @Nullable String make, int payload) {}

    /**
     * Author with HATEOAS / HAL-FORMS hypermedia surface enabled.
     *
     * <p>
     * Activating {@code @Queryable(hateoas = true)} weaves the
     * generated {@code AuthorController} so every successful
     * read/write response is wrapped in {@code EntityModel} (with
     * a self link + per-entity contributed links) or
     * {@code PagedModel} / {@code CursorPagedModel} for
     * collection responses, depending on the runtime body shape.
     * Write affordances ({@code PUT}/{@code PATCH}/{@code DELETE})
     * are emitted as HAL-FORMS {@code _templates} when the client
     * requests {@code application/prs.hal-forms+json} via the
     * {@code Accept} header. Pagination knobs work as on every
     * other entity ({@code ?page=&size=&sort=...},
     * {@code ?cursor=true&after=&before=}).
     * </p>
     *
     * <p>
     * The {@code company} reference is annotated
     * {@code @Relationship(generate = FIND)}, which surfaces in
     * the generated {@code AuthorController}'s HATEOAS responses
     * as a {@code _links.company} entry pointing at
     * {@code /companies/\{companyId}} when the relationship is
     * non-null. The default {@code @Relationship#hateoasLink()} is
     * {@code true}; set to {@code false} to suppress the link
     * surface.
     * </p>
     *
     * @param id      the unique identifier
     * @param name    the author display name (filterable, groupable)
     * @param company the publishing company (relationship advertised in HATEOAS responses)
     */
    @Queryable(filterable = true, aggregate = true, hateoas = true)
    @Secured(readRoles = "USER", writeRoles = "ADMIN")
    @GenerateTests
    public record Author(@Nullable UUID id, @Filter(operators = {
        Operator.EQ, Operator.LIKE, Operator.STARTS_WITH
        }) @Groupable String name, @Relationship(generate = RelationshipFeature.FIND) @Nullable Company company){

    }
}
