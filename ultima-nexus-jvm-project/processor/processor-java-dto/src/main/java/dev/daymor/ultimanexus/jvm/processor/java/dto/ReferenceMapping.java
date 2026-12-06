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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

/**
 * How a generated entity mapper carries to-one references between an entity and
 * its domain model.
 *
 * <p>
 * Each mapped reference is read through the related entity mapper's
 * {@link #METHOD}, selected by the {@link #QUALIFIER} so it never competes with
 * that mapper's full {@code toDomain}. The method maps the related row with its
 * own references left out: a reference names one row, and reading it must not
 * walk on to the rows that row names in turn. Every entity mapper offers the
 * method, so any entity can be the target of one.
 * </p>
 *
 * {@snippet :
 *
 * ReferenceMapping mapping
 *     = new ReferenceMapping(bookEntity, List.of(shelfEntityMapper), Set.of("shelf"), Set.of("shelf"));
 *
 * new MapperInterfaceGenerator(packageName, "BookEntityMapper", bookModel, specs, processor).withReferences(mapping);
 * }
 *
 * @param  entityType         the entity this mapper reads from.
 * @param  uses               the related entity mappers the references are
 *                            read through.
 * @param  mappedFields       the references read back.
 * @param  relationshipFields every relationship of the entity, left out of
 *                            its own reference method.
 * @author                    Malcolm Rozé
 * @see                       MapperInterfaceGenerator#withReferences(ReferenceMapping)
 * @since                     0.9.0
 */
public record ReferenceMapping(
    TypeName entityType, List<ClassName> uses, Set<String> mappedFields, Set<String> relationshipFields) {

    /** The reference method every entity mapper offers. */
    public static final String METHOD = "toReference";

    /** The qualifier selecting it. */
    public static final String QUALIFIER = "reference";

    /**
     * Defensively copies the collections, keeping their order: the emitted
     * annotations follow it.
     */
    public ReferenceMapping {

        uses = List.copyOf(uses);
        mappedFields = Collections.unmodifiableSet(new LinkedHashSet<>(mappedFields));
        relationshipFields = Collections.unmodifiableSet(new LinkedHashSet<>(relationshipFields));
    }

    /**
     * Adds a qualified {@code @Mapping} for every mapped reference to the
     * mapper method reading from this entity, and leaves any other method as
     * it is.
     *
     * <p>
     * Only the read from the entity carries references: writing one is the
     * persistence adapter's, which sets it by the related row's id rather
     * than by a copy a cascade could write back.
     * </p>
     *
     * @param  reverse    the method mapping a counterpart to the domain.
     * @param  sourceType the counterpart it reads from.
     * @return            the method, qualified where it reads the entity.
     */
    public MethodSpec qualify(final MethodSpec reverse, final TypeName sourceType) {

        if (!entityType.equals(sourceType)) {

            return reverse;
        }
        final MethodSpec.Builder method = reverse.toBuilder();

        for (final String field: mappedFields) {

            method.addAnnotation(AnnotationSpec.builder(DtoClassNames.MAPPING)
                .addMember("target", "$S", field)
                .addMember("source", "$S", field)
                .addMember("qualifiedByName", "$S", QUALIFIER)
                .build());
        }
        return method.build();
    }

    /**
     * Marks the reference method with the qualifier other mappers select it
     * by.
     *
     * @param  referenceMethod the method mapping the entity to the domain with
     *                         its references left out.
     * @return                 the qualified method.
     */
    public MethodSpec name(final MethodSpec referenceMethod) {

        return referenceMethod.toBuilder()
            .addAnnotation(AnnotationSpec.builder(DtoClassNames.NAMED).addMember("value", "$S", QUALIFIER).build())
            .build();
    }
}
