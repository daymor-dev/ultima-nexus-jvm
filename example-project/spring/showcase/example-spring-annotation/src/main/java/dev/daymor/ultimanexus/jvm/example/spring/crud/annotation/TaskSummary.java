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

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;

/**
 * Read-only projection over {@code AdvancedShowcase.Task}
 * exposing the task's identity, its description, and the owning
 * project's name (one-hop traversal through the
 * {@code Task.project} {@code @ManyToOne}).
 *
 * <p>
 * Backs the dedicated endpoint pair {@code GET /tasks/summaries}
 * and {@code GET /tasks/&#123;id&#125;/summary}. The
 * {@code projectName} component resolves through the framework's
 * convention one-hop traversal — one
 * {@code LEFT JOIN c.project project} is added to the query so a
 * task whose nullable {@code project} is {@code null} comes back
 * with {@code projectName: null} rather than being silently
 * dropped from the page.
 * </p>
 *
 * @param  id          the task identifier
 * @param  description the task description
 * @param  projectName the owning project's name, traversed via
 *                     the auto-detected {@code @ManyToOne}
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record TaskSummary(UUID id, String description, @Nullable String projectName)
    implements Projection<TaskEntity> {}
