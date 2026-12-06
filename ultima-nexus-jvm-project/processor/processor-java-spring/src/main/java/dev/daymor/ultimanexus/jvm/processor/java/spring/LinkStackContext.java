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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

/**
 * The many-to-many link surface a {@link LinkOutputPortEmitter} emits an
 * output port for.
 *
 * <p>
 * Groups the types the link stack resolves once and every emitter needs,
 * so a backend implementation reads them from one place rather than
 * taking a long parameter list that grows whenever the stack does.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile port = emitter.emit(context, outputPortClassName);
 * }
 *
 * @param  metadata         the owning entity's metadata.
 * @param  relationship     the many-to-many relationship being linked.
 * @param  joinRepository   the join entity's Spring Data repository type.
 * @param  joinEntity       the generated join entity type.
 * @param  compositeKey     the join entity's composite key type.
 * @param  targetRepository the related entity's Spring Data repository
 *                          type.
 * @param  processorName    the processor name written to
 *                          {@code @Generated}.
 * @author                  Malcolm Rozé
 * @see                     LinkOutputPortEmitter
 * @since                   0.9.0
 */
public record LinkStackContext(
    EntityMetadata metadata, RelationshipDescriptor relationship, ClassName joinRepository, ClassName joinEntity,
    ClassName compositeKey, ClassName targetRepository, String processorName) {

    /**
     * Returns whether the link surface reads the related entity, and
     * therefore needs its repository or table.
     *
     * @return whether a read side is generated.
     */
    public boolean hasReadSide() {

        return relationship.find() || relationship.count() || relationship.exists();
    }
}
