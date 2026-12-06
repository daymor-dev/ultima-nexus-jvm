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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;

/**
 * Names the Kotlin element type of a generated multiplatform client's list
 * operations.
 *
 * <p>
 * Most list elements are the entity's own generated body, which is emitted
 * alongside the client and so can be named directly. A linked-collection read
 * is different: it is typed on the <em>related</em> domain model, a JVM class
 * the multiplatform compiler never sees, which has a Kotlin peer only when
 * that related type is itself annotated for client generation. Naming it
 * would produce a client that compiles for some entities and not others.
 * </p>
 *
 * <p>
 * Such an element is therefore carried as the related row's id — what a client
 * sends back to link or unlink anyway, and a type the generator always
 * produces.
 * </p>
 *
 * <p>
 * An attachment listing is the other exception, for the opposite reason: its
 * element is the same shape for every entity, so the multiplatform runtime
 * carries it once and this names that runtime type rather than the server's
 * JVM contract, which the multiplatform compiler never sees.
 * </p>
 *
 * {@snippet :
 *
 * String element = new KmpElementTypes(metadata).nameOf(operation.elementType());
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpElementTypes {

    /** The entity whose client is being generated. */
    private final EntityMetadata metadata;

    /**
     * Creates a namer for one entity's client.
     *
     * @param entityMetadata the entity metadata.
     */
    KmpElementTypes(final EntityMetadata entityMetadata) {

        this.metadata = entityMetadata;
    }

    /**
     * Returns the Kotlin name a list operation's element type is written as.
     *
     * @param  elementType the operation's element type.
     * @return             the Kotlin type name.
     */
    String nameOf(final TypeName elementType) {

        if (ClientClassNames.STORED_FILE.equals(elementType)) {

            return KmpFileOperations.STORED_FILE;
        }

        // The server answers a linked read with the related records' bodies, not their ids; the
        // reference decodes the id out of each and ignores the rest, which is all a client closed
        // over the runtime's types can name.
        if (isRelatedModel(elementType)) {

            return ClientClassNames.KMP_REFERENCE;
        }
        return KotlinTypeNames.render(elementType);
    }

    private boolean isRelatedModel(final TypeName elementType) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null && relationship.targetModelType().equals(elementType)) {

                return true;
            }
        }
        return false;
    }
}
