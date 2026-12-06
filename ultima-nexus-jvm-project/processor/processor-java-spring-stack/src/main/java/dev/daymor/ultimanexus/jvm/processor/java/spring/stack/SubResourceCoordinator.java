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
import java.util.function.Consumer;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SubResourceControllerGenerator;

/**
 * Emits the controllers serving a child's rows under its parent's path, for
 * every {@code @ManyToOne} that owes one.
 *
 * <p>
 * A sub-resource controller exposes the child under the parent's
 * path — e.g. {@code GET /companies/{id}/departments} — so the
 * parent entity stays the REST aggregate root. One is owed when the
 * child declares {@link RelationshipDescriptor#subResource()}, and also
 * when the parent declared a read on its inverse collection: that read
 * asks for the same rows, and the child is the only side holding the
 * key that correlates them.
 * </p>
 *
 * <p>
 * An endpoint the parent asked for is generated only when this entity's own
 * stack can serve it — a listing needs its filtered read, a count its count
 * surface. When it cannot, the reason is reported as a note on this entity
 * rather than left to answer {@code 404} at run time.
 * </p>
 *
 * {@snippet :
 *
 * final List<JavaFile> files = new ArrayList<>();
 *
 * new SubResourceCoordinator(metadata, processorName, surfaces, notes).appendTo(files);
 * }
 *
 * @param  metadata      the entity metadata scanned for sub-resource relationships
 * @param  processorName the canonical processor name forwarded to each generator
 * @param  surfaces      the read surfaces this entity's stack generates
 * @param  notes         receives each declared endpoint that cannot be served, and why
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record SubResourceCoordinator(
    EntityMetadata metadata, String processorName, QuerySurfaces surfaces, Consumer<String> notes) {

    /**
     * Appends one {@link JavaFile} per sub-resource-flagged
     * {@code @ManyToOne} property to {@code sink}.
     *
     * @param sink the destination list of Java files
     */
    void appendTo(final List<JavaFile> sink) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }

            final RelationshipDescriptor rel = property.relationship();

            if (rel.type() != RelationshipDescriptor.Type.MANY_TO_ONE
                || !rel.subResource() && !rel.inverseReads().declared()) {

                continue;
            }

            final SubResourceEndpoints endpoints = endpointsFor(property.fieldName(), rel);

            if (!endpoints.any()) {

                continue;
            }
            final String parentPath = rel.targetRestPath();

            if (metadata.adapterPlan().hasReactiveRestInput()) {

                sink.add(new ReactiveSubResourceControllerGenerator(metadata, rel, parentPath, processorName, endpoints)
                    .generate());
            } else {

                sink.add(new SubResourceControllerGenerator(metadata, rel, parentPath, processorName, endpoints,
                    DomainReferences.domainFieldType(metadata, property)).generate());
            }
        }
    }

    private SubResourceEndpoints endpointsFor(final String field, final RelationshipDescriptor rel) {

        final InverseReads inverse = rel.inverseReads();
        final UnservedReads unserved = new UnservedReads(metadata, surfaces, notes);
        final String parent = rel.targetSourceType().simpleName() + '.' + inverse.fieldName();

        unserved.checkFind(parent, field, inverse.find());
        unserved.checkFind(metadata.entitySimpleName() + '.' + field, field, rel.subResource() && rel.find());
        unserved.checkCount(parent, field, inverse.count());
        return SubResourceEndpoints.forToOne(rel, surfaces, metadata.operations().hasFindAll());
    }
}
