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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CascadeOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record owning a bidirectional {@code @OneToMany} to
 * {@link PickTask} with orphan removal, exposed for wholesale-replace
 * through its {@code PATCH /projects/\{id}} endpoint.
 *
 * <p>
 * The {@code pickTasks} field uses
 * {@code @Relationship(type = ONE_TO_MANY, bidirectional = true,
 * mappedBy = "project", patchable = true)} so the generated entity
 * carries the inverse-FK {@code @OneToMany(mappedBy = "project")}
 * mapping and {@code PickTask} owns the {@code @ManyToOne project}
 * reference. A wholesale-replace patch on {@code /pick-tasks} swaps the
 * child set, re-pointing the dropped children's foreign key (orphan
 * removal is left off, so the wholesale-replace is non-destructive —
 * the parent endpoint unlinks rather than deletes).
 * </p>
 *
 * {@snippet :
 *
 * Project project = Project.builder().name("Apollo").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  name      The project name (non-nullable).
 * @param  pickTasks The project pickTasks (bidirectional one-to-many,
 *                   wholesale-replaceable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
@Queryable(filterable = true)
public record Project(
    @Nullable UUID id, String name,
    @Relationship(
        type = RelationshipType.ONE_TO_MANY,
        bidirectional = true,
        mappedBy = "project",
        patchable = true,
        cascade = {
            CascadeOperation.PERSIST, CascadeOperation.MERGE
        }) @Nullable Set<PickTask> pickTasks){
}
