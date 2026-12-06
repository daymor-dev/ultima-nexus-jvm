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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FieldLink.LinkKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendStep;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldPresentation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacet;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacets;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reports a view that names a field the entity does not have.
 *
 * <p>
 * A misspelled column is otherwise invisible: the field simply does not appear,
 * and the page looks like it was generated correctly. Reporting it where it is
 * written turns a bug someone finds in the browser into one the compiler
 * catches, which is the whole reason the column list is declared in the source
 * rather than configured elsewhere.
 * </p>
 *
 * {@snippet :
 * FrontendViewShapeValidator.validate(metadata, view, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendViewShape
 * @since  0.9.0
 */
final class FrontendViewShapeValidator {

    /** Introduces the relationship a conditional field names. */
    private static final String SHOWN_WITH = " is shown with \"";

    /** Opens a diagnostic about one list filter. */
    private static final String FILTERABLE_NAMES = "@ListView(filterable) names \"";

    /** The annotation generating an entity's service. */
    private static final String GENERATE_STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The annotation generating an entity's typed client. */
    private static final String GENERATE_CLIENT_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateClient";

    /** Joins a declaration to the entity it is on. */
    private static final String ON = " on ";

    private FrontendViewShapeValidator() {

        // Not instantiable
    }

    /**
     * Reports every field name a view declares that the entity does not show, every misused {@code @UiField}, every
     * list filter the entity cannot serve, and every relationship a web form cannot choose from.
     *
     * @param metadata    the entity the views belong to.
     * @param view        the entity's resolved frontend view surface, or
     *                    {@code null} when it requests no frontend.
     * @param servable    the filter surface the entity's backend serves, which a list filter needs a parameter of.
     * @param environment the host compiler services, or {@code null} when
     *                    unavailable.
     */
    static void validate(
        final EntityMetadata metadata, final @Nullable FrontendViewModel view, final QueryConfig servable,
        final @Nullable SourceEnvironment environment) {

        if (view == null || environment == null) {

            return;
        }
        final Consumer<String> errors = message -> environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.error(message, source));
        validatePresentation(metadata, view, errors);
        QueueOnlyPrecondition.validate(metadata, view, errors);
        validateWebRelationships(metadata, view, environment, errors);

        if (!view.shape().isStated()) {

            return;
        }
        validateShape(metadata, view, errors);
        final ListFacets.Resolution facets = ListFacets.resolve(view, servable);
        facets.problems().forEach(problem -> errors.accept(problem + ON + metadata.entitySimpleName() + '.'));
        validateOfflineFacets(metadata, view, facets, errors);
        validateRelatedTargets(metadata, view, facets, environment, errors);
    }

    private static
        void validateShape(final EntityMetadata metadata, final FrontendViewModel view, final Consumer<String> errors) {

        final Set<String> known = new LinkedHashSet<>();

        for (final FrontendFieldModel field: view.fields()) {

            known.add(field.name());
        }
        final FrontendViewShape shape = view.shape();
        report(metadata, shape.columns(), known, "@ListView(columns)", errors);
        report(metadata, shape.sortable(), known, "@ListView(sortable)", errors);
        report(metadata, shape.filterable(), known, "@ListView(filterable)", errors);
        report(metadata, shape.detail(), known, "@DetailView(fields)", errors);

        for (final FrontendStep step: shape.steps()) {

            report(metadata, step.fields(), known, "@Wizard step \"" + step.title() + "\"", errors);
        }
    }

    private static void report(
        final EntityMetadata metadata, final List<String> declared, final Set<String> known, final String member,
        final Consumer<String> errors) {

        for (final String name: declared) {

            if (!known.contains(name)) {

                errors.accept(member
                    + ON
                    + metadata.entitySimpleName()
                    + " names \""
                    + name
                    + "\", which is not a field the views can show. The fields available are "
                    + String.join(", ", known)
                    + ". Embedded types are not shown directly.");
            }
        }
    }

    // A conditional field is hidden until its relationship has a value, so the relationship has to be one the form
    // can give a value: a to-one field of the same entity. {0} names the chosen row, which only a conditional field
    // has.
    private static void validatePresentation(
        final EntityMetadata metadata, final FrontendViewModel view, final Consumer<String> errors) {

        for (final FrontendFieldModel field: view.fields()) {

            final FieldPresentation presentation = field.presentation();
            final String subject = "@UiField on " + metadata.entitySimpleName() + '.' + field.name();

            if (presentation.conditional()) {

                validateShownWith(view, field, subject, errors);
            }

            if (!presentation.conditional() && !presentation.contextLabel().isEmpty()) {

                errors.accept(subject
                    + " uses {0} in its label without shownWith. {0} names the chosen related row,"
                    + " so it needs the relationship the field is shown with.");
            }

            if (!presentation.optionLabel().isEmpty() && field.link().kind() == LinkKind.NONE) {

                errors.accept(subject
                    + " sets optionLabel, which names a related entity's property, on a field that"
                    + " is not a relationship.");
            }
        }
    }

    // An offline list matches the rows the device holds, and a row does not carry its to-many links: a chip for one
    // would narrow nothing while the list said it was filtered.
    private static void validateOfflineFacets(
        final EntityMetadata metadata, final FrontendViewModel view, final ListFacets.Resolution facets,
        final Consumer<String> errors) {

        if (!view.offline()) {

            return;
        }

        for (final ListFacet facet: facets.facets()) {

            if (facet.kind() == ListFacet.Kind.TO_MANY) {

                errors.accept(FILTERABLE_NAMES
                    + facet.field().name()
                    + "\" on the offline "
                    + metadata.entitySimpleName()
                    + " list, which filters the rows the device holds; a row does not"
                    + " carry its to-many links. Filter an offline list by an enum or a to-one relationship, or remove"
                    + " offline = true.");
            }
        }
    }

    // A web list reads a relationship's choices through the related entity's own service, or its typed client under
    // the client binding, and labels them with a property it must have; a missing one would fail inside generated
    // code, or at runtime on the first rendered list.
    private static void validateRelatedTargets(
        final EntityMetadata metadata, final FrontendViewModel view, final ListFacets.Resolution facets,
        final SourceEnvironment environment, final Consumer<String> errors) {

        final boolean web
            = view.renderers().contains(FrontendViewModel.VAADIN) || view.renderers().contains(FrontendViewModel.HTMX);

        for (final ListFacet facet: facets.facets()) {

            if (facet.related()) {

                targetOf(metadata, facet.field().name()).flatMap(environment::findType)
                    .ifPresent(target -> validateTarget(metadata, view, facet, target, web, errors));
            }
        }
    }

    private static void validateTarget(
        final EntityMetadata metadata, final FrontendViewModel view, final ListFacet facet, final SourceType target,
        final boolean web, final Consumer<String> errors) {

        final String subject = FILTERABLE_NAMES + facet.field().name() + "\"" + ON + metadata.entitySimpleName();

        if (web) {

            validateChoices(subject + ", whose choices a web list", view, facet.field(), target, ".", errors);
        } else {

            validateLabel(subject, facet.field(), target, errors);
        }
    }

    // The related entity must be one the views can read, and carry the property that labels its rows.
    private static void validateChoices(
        final String subject, final FrontendViewModel view, final FrontendFieldModel field, final SourceType target,
        final String remedy, final Consumer<String> errors) {

        final String reach = reachOf(view);

        if (!target.hasAnnotation(reach)) {

            errors.accept(subject
                + " reads through "
                + target.simpleName()
                + channelOf(view)
                + ", which it does not generate. Add @"
                + reach.substring(reach.lastIndexOf('.') + 1)
                + " to "
                + target.simpleName()
                + remedy);
        }
        validateLabel(subject, field, target, errors);
    }

    private static void validateLabel(
        final String subject, final FrontendFieldModel field, final SourceType target, final Consumer<String> errors) {

        final String optionLabel = field.presentation().optionLabel();

        if (!optionLabel.isEmpty()
            && target.properties().stream().noneMatch(property -> property.simpleName().equals(optionLabel))) {

            errors.accept(subject
                + ", labelled by @UiField(optionLabel = \""
                + optionLabel
                + "\"), which "
                + target.simpleName()
                + " does not declare.");
        }
    }

    private static String reachOf(final FrontendViewModel view) {

        if (view.clientBound()) {

            return GENERATE_CLIENT_FQN;
        }
        return GENERATE_STACK_FQN;
    }

    private static String channelOf(final FrontendViewModel view) {

        if (view.clientBound()) {

            return "'s typed client";
        }
        return "'s service";
    }

    private static Optional<String> targetOf(final EntityMetadata metadata, final String field) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (property.fieldName().equals(field) && relationship != null) {

                return Optional.of(relationship.targetSourceType().canonicalName());
            }
        }
        return Optional.empty();
    }

    // The relationship must be one the form can choose, or the field could never appear; and a field hidden until then
    // is empty until then, so it cannot also be required.
    private static void validateShownWith(
        final FrontendViewModel view, final FrontendFieldModel field, final String subject,
        final Consumer<String> errors) {

        final String relation = field.presentation().shownWith();
        final FrontendFieldModel target
            = view.fields().stream().filter(other -> other.name().equals(relation)).findFirst().orElse(null);

        if (target == null || !target.link().toOne()) {

            errors.accept(subject
                + SHOWN_WITH
                + relation
                + "\", which is not a to-one relationship of the"
                + " entity. shownWith names the relationship whose choice gives the field its meaning, such as an"
                + " album for a track's position.");
        } else if (!target.editable()) {

            errors.accept(subject
                + SHOWN_WITH
                + relation
                + "\", which the form cannot choose, so the field"
                + " would never appear. Make the relationship editable, or remove shownWith.");
        }

        if (field.required()) {

            errors.accept(subject
                + " is required, but it is hidden and empty until \""
                + relation
                + "\" is chosen."
                + " Remove the presence constraint, or remove shownWith.");
        }
    }

    // The Vaadin and htmx forms choose a to-one relationship from the related rows, which they read through the related
    // entity's own service, or its typed client under the client binding, and show by the property the field labels
    // them with; a related entity that offers neither would fail inside generated code the author never wrote.
    private static void validateWebRelationships(
        final EntityMetadata metadata, final FrontendViewModel view, final SourceEnvironment environment,
        final Consumer<String> errors) {

        if (!view.renderers().contains(FrontendViewModel.VAADIN)
            && !view.renderers().contains(FrontendViewModel.HTMX)) {

            return;
        }

        for (final FrontendFieldModel field: view.fields()) {

            if (FrontendPickers.picks(field)) {

                targetOf(metadata, field.name()).flatMap(environment::findType)
                    .ifPresent(target -> validatePicker(metadata, view, field, target, errors));
            }
        }
    }

    private static void validatePicker(
        final EntityMetadata metadata, final FrontendViewModel view, final FrontendFieldModel field,
        final SourceType target, final Consumer<String> errors) {

        final String subject = "The form of "
            + metadata.entitySimpleName()
            + " chooses \""
            + field.name()
            + "\", whose choices a web form";

        validateChoices(subject, view, field, target,
            ", or make the field read-only in the form with @DtoField(readOnly = true).", errors);

        if (view.clientBound()) {

            FrontendPickerBuilder.refusal(metadata, field, target).ifPresent(errors);
        }
    }
}
