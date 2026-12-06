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

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CascadeOperation;
import dev.daymor.ultimanexus.jvm.annotation.CompositeKey;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * Advanced relationship and inheritance showcase, complementing the
 * all-in-one {@link SpringRestApi} demo.
 *
 * <p>
 * Where {@code SpringRestApi} demonstrates the common path
 * ({@code @ManyToOne} auto-detection, intermediate link entity for
 * {@code @ManyToMany}, and single-table inheritance), this class
 * covers the less common but fully supported options:
 * </p>
 * <ul>
 * <li><b>Project / Task</b>: bidirectional {@code @OneToMany} with
 * {@code orphanRemoval} and explicit cascade operations.</li>
 * <li><b>UserProfile / User</b>: explicit
 * {@link RelationshipType#ONE_TO_ONE} with a custom
 * {@code joinColumn} name.</li>
 * <li><b>Student / Course</b>: {@code @ManyToMany} with
 * {@code joinTable = true} for the direct {@code @JoinTable}
 * mapping variant instead of an intermediate entity.</li>
 * <li><b>TenantConfig</b>: composite key via
 * {@link CompositeKey @CompositeKey} — see
 * {@link TenantConfig}.</li>
 * </ul>
 *
 * {@snippet :
 * // All advanced types below are picked up by the annotation
 * // processor in the same compilation unit, each generating its
 * // own hexagonal stack.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AdvancedShowcase {

    private AdvancedShowcase() {

        // Not instantiable
    }

    /**
     * Project with a bidirectional {@code @OneToMany} to Task and
     * inverse-side filter paths on the project filter request.
     *
     * <p>
     * The {@code tasks} field uses
     * {@code @Relationship(bidirectional = true, orphanRemoval = true,
     * cascade = {PERSIST, MERGE})} so the processor generates the
     * inverse {@code @ManyToOne} mapping on {@link Task} and the
     * owning side manages child lifecycle.
     * </p>
     *
     * <p>
     * {@code @Queryable(filterable = true)} enables the typed
     * {@code ProjectFilterRequest} which (because {@link Task} owns
     * the {@code @ManyToOne project} reference) carries the
     * inverse-side {@code tasksId*} components. The framework
     * compiles {@code GET /projects?tasksIdEq=<taskId>} to a single
     * {@code EXISTS (SELECT 1 FROM TaskEntity t WHERE t.project = root
     * AND t.id = :taskId)} subquery — no JPA collection navigation
     * is involved at filter time. With
     * {@code @Filter(inverseTraversable = true)} on
     * {@link Task#project} the request also exposes deeper scalar
     * leaves of {@code Task} prefixed with {@code tasks.} (e.g.
     * {@code tasksDescriptionEq}).
     * </p>
     *
     * @param id    the unique identifier
     * @param name  the project name (non-nullable)
     * @param tasks the project tasks (bidirectional one-to-many)
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack
    @GenerateTests
    @Queryable(filterable = true)
    public record Project(
        @Nullable UUID id, String name,
        @Relationship(
            type = RelationshipType.ONE_TO_MANY,
            bidirectional = true,
            mappedBy = "project",
            orphanRemoval = true,
            cascade = {
                CascadeOperation.PERSIST, CascadeOperation.MERGE
            }) @Nullable Set<Task> tasks){
    }

    /**
     * Task belonging to a {@link Project} (inverse side of the
     * bidirectional relationship).
     *
     * <p>
     * {@code @Queryable(filterable = true)} enables the typed
     * {@code TaskFilterRequest} so callers can find tasks the usual
     * way ({@code GET /tasks?descriptionEq=...},
     * {@code GET /tasks?projectIdEq=<projectId>}). On the
     * {@code project} field, {@code @Filter(inverseTraversable = true)}
     * is the user opt-in that exposes the deeper inverse-side path
     * on the project's filter request — see the inverse-side
     * documentation on {@link Project}.
     * </p>
     *
     * @param id          the unique identifier
     * @param description the task description (non-nullable)
     * @param project     the owning project (auto-detected
     *                    {@code @ManyToOne})
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack
    @GenerateTests
    @Queryable(filterable = true, projections = TaskSummary.class)
    public record Task(
        @Nullable UUID id, String description, @Filter(inverseTraversable = true)
        @Relationship(generate = RelationshipFeature.FIND) @Nullable Project project) {}

    /**
     * User profile with an explicit {@code @OneToOne} to
     * {@link User} and a custom {@code joinColumn} name.
     *
     * @param id   the unique identifier
     * @param bio  the profile biography (non-nullable)
     * @param user the owning user (explicit one-to-one)
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack
    public record UserProfile(
        @Nullable UUID id, String bio,
        @Relationship(type = RelationshipType.ONE_TO_ONE, joinColumn = "user_fk") @Nullable User user) {}

    /**
     * User with a single profile (inverse side of
     * {@link UserProfile}).
     *
     * @param id       the unique identifier
     * @param username the username (non-nullable)
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack(entity = @EntityConfig(tableName = "app_user"))
    public record User(@Nullable UUID id, String username) {}

    /**
     * Student with a {@code @ManyToMany} to {@link Course} using
     * the direct {@code @JoinTable} variant
     * ({@code joinTable = true}) instead of an intermediate
     * link entity.
     *
     * @param id      the unique identifier
     * @param name    the student name (non-nullable)
     * @param courses the enrolled courses (direct join table)
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack
    public record Student(
        @Nullable UUID id, String name,
        @Relationship(type = RelationshipType.MANY_TO_MANY, joinTable = true, generate = {
            RelationshipFeature.FIND, RelationshipFeature.COUNT
        }) @Nullable Set<Course> courses){
    }

    /**
     * Course enrolling many students (inverse side of the
     * {@link Student} many-to-many).
     *
     * @param id    the unique identifier
     * @param title the course title (non-nullable)
     */
    @GenerateDto(mode = GenerateDtoMode.NONE)
    @GenerateStack
    public record Course(@Nullable UUID id, String title) {}
}
