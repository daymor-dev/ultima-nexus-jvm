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

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose database migration is rendered as a Liquibase
 * changeset instead of the project-default Flyway script.
 *
 * <p>
 * {@link GenerateMigration} overrides the build-level migration provider
 * for this single entity, so the annotation processor emits a Liquibase
 * changelog ({@code db.changelog-master.sql}) for {@code SavedSearch} while
 * the rest of the application keeps its Flyway scripts. This is the
 * per-entity provider override the pure build-level setting cannot show.
 * </p>
 *
 * <p>
 * {@code label} was added after the {@code saved_search} table was created:
 * the migration lock keeps the table's creation changeset exactly as it was
 * applied and the generator adds the nullable column in a changeset of its own.
 * </p>
 *
 * {@snippet :
 *
 * SavedSearch savedSearch = SavedSearch.builder().url("https://example.com").build();
 * }
 *
 * @param  id    The unique identifier.
 * @param  url   The savedSearched URL (non-nullable).
 * @param  label The name the search is listed under, if it has one.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateMigration(provider = GenerateMigration.Provider.LIQUIBASE)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record SavedSearch(@Nullable UUID id, String url, @Nullable String label) {}
