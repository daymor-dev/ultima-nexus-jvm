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
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedThrough;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A reply to an {@link Annotation}, owned through it, on the reactive stack.
 *
 * <p>
 * A reply has no owner of its own: {@link OwnedThrough} makes it follow the
 * annotation it answers. A courier reads a reply when they may read its
 * annotation — their own, or one its owner published — and adds, changes or
 * removes one only on an annotation that is theirs (or shared, for a
 * {@code DISPATCHER}). Knowing an annotation's identifier is therefore not
 * enough to list, add to or delete its replies.
 * </p>
 *
 * <p>
 * Spring Data's criteria have no sub-select, so this store resolves the
 * annotations the caller reaches first and narrows the replies to them by
 * foreign key.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/annotation-replies {"text":"Thanks","annotation":{"id":"<bobsAnnotation>"}} as alice
 * // -> 404, and Bob's annotation gains no reply
 * }
 *
 * @param  id         The unique identifier.
 * @param  text       The reply text (non-nullable).
 * @param  annotation The annotation the reply answers.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@GenerateTests
@OwnedThrough("annotation")
public record AnnotationReply(
    @Nullable UUID id, String text,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = {
        RelationshipFeature.FIND, RelationshipFeature.SUB_RESOURCE
    }) @Nullable Annotation annotation){

}
