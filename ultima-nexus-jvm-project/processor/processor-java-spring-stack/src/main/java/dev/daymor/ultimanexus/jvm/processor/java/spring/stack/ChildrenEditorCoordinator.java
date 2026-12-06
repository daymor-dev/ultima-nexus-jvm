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

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditingRequirements;
import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ChildrenEditorAuthorizerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ChildrenEditorRestGenerator;

/**
 * Emits what a parent's {@code CHILDREN_EDITOR} asks of the child's stack: the accessor the parent's web form edits
 * the ordered children through, the authorizer applying the child's own role rules to it when the child is secured
 * and, when the child has a blocking REST input, the controller serving the same accessor to a client with no page of
 * its own.
 *
 * <p>
 * The declaration sits on the parent's collection, but only the child holds the key tying its rows to the parent, the
 * properties a row edits and the service that stores them, so the child's stack serves it. A declaration this stack
 * cannot serve is reported as a note on the child naming what is missing, rather than left to fail when the parent's
 * form is compiled.
 * </p>
 *
 * {@snippet :
 *
 * new ChildrenEditorCoordinator(metadata, processorName, notes).appendTo(files);
 * }
 *
 * @param  metadata      the child entity metadata scanned for parents asking for it.
 * @param  processorName the canonical processor name forwarded to the generator.
 * @param  notes         receives each declaration that cannot be served, and why.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record ChildrenEditorCoordinator(EntityMetadata metadata, String processorName, Consumer<String> notes) {

    /**
     * Appends the accessor, and the controller over it, of every parent asking for it.
     *
     * @param sink the destination list of Java files.
     */
    void appendTo(final List<JavaFile> sink) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }
            final RelationshipDescriptor rel = property.relationship();
            final ChildrenEditing editing = rel.inverseReads().editing();

            if (rel.type() != RelationshipDescriptor.Type.MANY_TO_ONE || editing == null) {

                continue;
            }
            final String unserved = ChildrenEditingRequirements.unserved(metadata, property, editing);

            if (unserved.isEmpty()) {

                authorizer(editing).ifPresent(sink::add);
                sink.add(new ChildrenEditorGenerator(metadata, rel, processorName,
                    DomainReferences.domainFieldType(metadata, property)).generate());

                if (restServed()) {

                    sink.add(new ChildrenEditorRestGenerator(metadata, rel, processorName).controller());
                }
            } else {

                notes.accept(editing.parentSource().simpleName()
                    + '.'
                    + editing.collection()
                    + " declares CHILDREN_EDITOR, which "
                    + metadata.entitySimpleName()
                    + " cannot serve: "
                    + unserved);
            }
        }
    }

    private Optional<JavaFile> authorizer(final ChildrenEditing editing) {

        return new ChildrenEditorAuthorizerGenerator(metadata, editing, processorName).generate();
    }

    // A client with no page of its own reaches the editor over REST, which only a blocking REST input serves.
    private boolean restServed() {

        return metadata.adapterPlan().hasRestInput() && !metadata.adapterPlan().hasReactiveRestInput();
    }
}
