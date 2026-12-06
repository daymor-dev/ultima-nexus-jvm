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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponents;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceQueryConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Decides which to-one pickers of a web form can search the related rows by typing, and how.
 *
 * <p>
 * A picker can search when the property that labels the related entity's rows is one the related entity lets its
 * callers filter by with a text match, and when its identifier type is known, since a row chosen from a page has to
 * be read back by identifier. Everything else keeps the drop-down listing the rows, so no row is hidden by a filter
 * the related entity does not serve.
 * </p>
 *
 * {@snippet :
 *
 * FrontendPickerSearches searches = FrontendPickerSearches.resolve(metadata, fields, environment);
 *
 * Optional<FrontendPickerSearches.Plan> team = searches.of("team");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendPickerSearches {

    /** The case-insensitive text match, preferred when the related entity serves it. */
    private static final String IGNORING_CASE = "I_CONTAINS";

    /** The text match. */
    private static final String CASE_SENSITIVE = "CONTAINS";

    /** The interface an entity declares its identifier type through. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** How many supertypes are followed looking for the identifier type. */
    private static final int HIERARCHY_DEPTH = 8;

    /** The searches, by the relationship's field name. */
    private final Map<String, Plan> plans;

    private FrontendPickerSearches(final Map<String, Plan> plans) {

        this.plans = plans;
    }

    /**
     * Returns the resolution where no picker searches.
     *
     * @return the empty resolution.
     */
    static FrontendPickerSearches none() {

        return new FrontendPickerSearches(Map.of());
    }

    /**
     * Resolves how each picker among the fields can search.
     *
     * @param  metadata    the entity under generation.
     * @param  fields      the fields the form shows.
     * @param  environment the host compiler services, or {@code null} when unavailable.
     * @return             the resolution.
     */
    static FrontendPickerSearches resolve(
        final EntityMetadata metadata, final List<FrontendFieldModel> fields,
        final @Nullable SourceEnvironment environment) {

        if (environment == null) {

            return none();
        }
        final Map<String, Plan> resolved = new LinkedHashMap<>();

        for (final FrontendFieldModel field: fields) {

            if (FrontendPickers.picks(field)) {

                planOf(metadata, field, environment).ifPresent(plan -> resolved.put(field.name(), plan));
            }
        }
        return new FrontendPickerSearches(Map.copyOf(resolved));
    }

    /**
     * Returns how a picker searches.
     *
     * @param  field the relationship's field name.
     * @return       the plan, or nothing when the picker lists every row it offers.
     */
    Optional<Plan> of(final String field) {

        return Optional.ofNullable(plans.get(field));
    }

    /**
     * Returns the name of the accessor method finding the choices matching what was typed.
     *
     * @param  field the relationship.
     * @return       the method name.
     */
    static String matchesMethod(final FrontendFieldModel field) {

        return field.name() + "Matches";
    }

    /**
     * Returns the name of the accessor method answering the choice of one identifier.
     *
     * @param  field the relationship.
     * @return       the method name.
     */
    static String optionMethod(final FrontendFieldModel field) {

        return field.name() + "Option";
    }

    /**
     * Returns the search a form field declares, reading both through the generated accessor.
     *
     * @param  accessor the name the form holds the accessor under.
     * @param  field    the relationship.
     * @return          the search's declaration.
     */
    static CodeBlock declaration(final String accessor, final FrontendFieldModel field) {

        return CodeBlock.of("new $T($N::$L, $N::$L)", FrontendClassNames.FRONTEND_PICKER_SEARCH, accessor,
            matchesMethod(field), accessor, optionMethod(field));
    }

    private static Optional<Plan> planOf(
        final EntityMetadata metadata, final FrontendFieldModel field, final SourceEnvironment environment) {

        final String label = field.presentation().optionLabel();

        if (label.isEmpty()) {

            return Optional.empty();
        }
        return metadata.properties()
            .stream()
            .filter(property -> property.fieldName().equals(field.name()))
            .map(PropertyDescriptor::relationship)
            .filter(relationship -> relationship != null)
            .map(RelationshipDescriptor::targetSourceType)
            .map(ClassName::canonicalName)
            .findFirst()
            .flatMap(environment::findType)
            .flatMap(target -> planOf(target, label));
    }

    private static Optional<Plan> planOf(final SourceType target, final String label) {

        final Optional<TypeName> identifier = identifierOf(target, HIERARCHY_DEPTH);
        final QueryConfig surface
            = SourceQueryConfigResolver.resolve(target, target.packageName(), target.simpleName());

        if (identifier.isEmpty() || !surface.filterEnabled()) {

            return Optional.empty();
        }
        final List<QueryRequestComponent> components = QueryRequestComponents.of(surface);

        return Stream.of(IGNORING_CASE, CASE_SENSITIVE)
            .flatMap(operator -> IntStream.range(0, components.size())
                .filter(position -> matches(components.get(position), operator, label))
                .mapToObj(position -> new Plan(label, operator, identifier.get(), position, components.size()))
                .limit(1))
            .findFirst();
    }

    private static boolean matches(final QueryRequestComponent component, final String operator, final String label) {

        return component.operator().equals(operator)
            && component.dottedPath().equals(label)
            && TypeName.get(String.class).equals(component.type());
    }

    private static Optional<TypeName> identifierOf(final SourceType type, final int depth) {

        if (depth == 0) {

            return Optional.empty();
        }

        for (final SourceTypeRef iface: type.interfaces()) {

            if (iface.qualifiedName().startsWith(IDENTIFIABLE_FQN) && iface.typeArguments().size() == 1) {

                return Optional.of(iface.typeArguments().get(0).typeName());
            }
        }
        return type.superclass().flatMap(SourceTypeRef::declaration).flatMap(parent -> identifierOf(parent, depth - 1));
    }

    /**
     * How one picker searches the related rows.
     *
     * @param label      the related entity's property the text is matched against, which labels its rows.
     * @param operator   the text-match operator the related entity serves for it.
     * @param idType     the related entity's identifier type.
     * @param component  the position of the match in the related entity's typed filter record.
     * @param components how many components that record has.
     */
    record Plan(String label, String operator, TypeName idType, int component, int components) {}
}
