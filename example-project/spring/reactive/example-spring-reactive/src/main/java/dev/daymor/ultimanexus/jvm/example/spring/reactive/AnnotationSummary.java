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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;

/**
 * The slim view of an {@link Annotation}: its id and note, without the owner or the published flag.
 *
 * <p>
 * Served by the reactive named-projection endpoints of the annotation. The entity is owned and generates its
 * functional tests, so the generated suite composes the projection checks that hold on the reactive store and leaves
 * out the Hibernate statement count, which a R2DBC entity cannot answer.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSummary summary = new AnnotationSummary(UUID.randomUUID(), "Gate code 4711");
 * }
 *
 * @param  id   The unique identifier.
 * @param  note The note text.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
public record AnnotationSummary(UUID id, String note) implements Projection<AnnotationEntity> {}
