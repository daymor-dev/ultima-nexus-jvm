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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

/**
 * Emits how a generated mapper crosses a value-object grouping one end of it
 * has and the other does not.
 *
 * <p>
 * The domain type can be the user's own flat record while the generated type
 * on the other end nests some of its members in a grouped embeddable. Every
 * mapper method crossing that boundary needs a {@code @Mapping} per grouped
 * member, and an in-place update needs the group rebuilt wholesale by a
 * {@code default} factory, since the embeddable is immutable.
 * </p>
 *
 * {@snippet :
 *
 * FlattenedGroupMappings groups = new FlattenedGroupMappings(flattenedGroups, domainType);
 *
 * groups.addMappings(method, true);
 * groups.factories().forEach(mapper::addMethod);
 * }
 *
 * @author Malcolm Rozé
 * @see    MapperInterfaceGenerator
 * @since  0.9.0
 */
final class FlattenedGroupMappings {

    /** The groupings the two ends of the mapper disagree on. */
    private final List<FlattenedGroup> groups;

    /** The flat domain type the factories read from. */
    private final TypeName domainType;

    /**
     * Creates the emitter for one mapper's groupings.
     *
     * @param flattened the groupings the domain type does not share.
     * @param domain    the flat domain type.
     */
    FlattenedGroupMappings(final List<FlattenedGroup> flattened, final TypeName domain) {

        this.groups = List.copyOf(flattened);
        this.domainType = domain;
    }

    /**
     * Returns the {@code default} factory methods, one per grouping.
     *
     * @return the factories.
     */
    List<MethodSpec> factories() {

        return groups.stream().map(this::factory).toList();
    }

    /**
     * A {@code default} method that builds a grouped embeddable from the flat domain.
     *
     * <p>
     * MapStruct discovers same-interface default methods and uses them for a
     * conversion it cannot otherwise perform. The generated embeddable is
     * immutable, so an update method — which writes into an object that already
     * exists — has no setter to reach its members through; replacing the whole
     * value is the only way to carry a change into it.
     * </p>
     *
     * @param  group The grouping to build.
     * @return       The factory method.
     */
    private MethodSpec factory(final FlattenedGroup group) {

        final CodeBlock arguments = group.members()
            .stream()
            .map(member -> CodeBlock.of("$N.$N()", MapperInterfaceGenerator.SOURCE_PARAM, member))
            .collect(CodeBlock.joining(", "));

        return MethodSpec.methodBuilder("map" + capitalise(group.holder()))
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(group.type())
            .addParameter(domainType, MapperInterfaceGenerator.SOURCE_PARAM)
            .beginControlFlow(MapperInterfaceGenerator.NULL_GUARD, MapperInterfaceGenerator.SOURCE_PARAM)
            .addStatement(MapperInterfaceGenerator.RETURN_NULL)
            .endControlFlow()
            .addStatement("return new $T($L)", group.type(), arguments)
            .build();
    }

    /**
     * The name with its first letter upper-cased.
     *
     * @param  name The name.
     * @return      The capitalised name.
     */
    private static String capitalise(final String name) {

        if (name.isEmpty()) {

            return name;
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /**
     * A {@code @Mapping} naming where a member is read from.
     *
     * @param  source the member on the source side
     * @param  target the member on the target side
     * @return        the annotation
     */
    private static AnnotationSpec pathMapping(final String source, final String target) {

        return AnnotationSpec.builder(DtoClassNames.MAPPING)
            .addMember(MapperInterfaceGenerator.SOURCE_PARAM, "$S", source)
            .addMember("target", "$S", target)
            .build();
    }

    /**
     * Replaces each grouped member wholesale, for a method that updates in place.
     *
     * <p>
     * An update writes into an object that already exists, and the generated
     * embeddable is immutable — it has getters and a constructor and no setter,
     * so there is nothing to write a nested path into. The group is therefore
     * mapped as one target, built by the {@code default} factory method below
     * from the flat members MapStruct can still read.
     * </p>
     *
     * @param method The method being built.
     */
    void addReplacements(final MethodSpec.Builder method) {

        for (final FlattenedGroup group: groups) {

            method.addAnnotation(pathMapping(MapperInterfaceGenerator.SOURCE_PARAM, group.holder()));
        }
    }

    /**
     * Adds the {@code @Mapping} pairs that cross a value-object grouping.
     *
     * <p>
     * Only one side of a mapper method is grouped, so the direction decides
     * which end carries the nested path: mapping towards the grouped type reads
     * flat members and writes nested ones, and the reverse mapping does the
     * opposite.
     * </p>
     *
     * @param method          the method being built
     * @param targetIsGrouped whether the grouping is on the target side
     */
    void addMappings(final MethodSpec.Builder method, final boolean targetIsGrouped) {

        for (final FlattenedGroup group: groups) {

            for (final String member: group.members()) {

                if (targetIsGrouped) {

                    method.addAnnotation(pathMapping(member, group.pathOf(member)));
                } else {

                    method.addAnnotation(pathMapping(group.pathOf(member), member));
                }
            }
        }
    }
}
