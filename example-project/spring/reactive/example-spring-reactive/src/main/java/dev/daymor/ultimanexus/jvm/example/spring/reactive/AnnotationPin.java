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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A courier's pin on an {@link Annotation}, on the reactive stack.
 *
 * <p>
 * The pin is the courier's own, and {@link OwnedBy} decides that. The annotation
 * it points at is another question: it belongs to somebody else, and storing a
 * reference to it is only allowed for an annotation the caller may read. A
 * courier can pin their own annotation or one its owner published, and never a
 * private one of another courier: the request is answered {@code 404}, as for an
 * annotation that does not exist, so naming a private identifier neither attaches
 * it nor confirms it exists.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/annotation-pins {"note":"Look at this","annotation":{"id":"<bobsPrivateAnnotation>"}} as alice
 * // -> 404, and nothing is stored
 * }
 *
 * @param  id         The unique identifier.
 * @param  note       The pin's note (non-nullable).
 * @param  owner      The subject the pin belongs to.
 * @param  annotation The annotation the pin points at.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy("owner")
public record AnnotationPin(
    @Nullable UUID id, String note, @Nullable String owner,
    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Annotation annotation) {}
