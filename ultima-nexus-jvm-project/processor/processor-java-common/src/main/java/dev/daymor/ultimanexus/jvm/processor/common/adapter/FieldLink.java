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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Locale;
import java.util.Objects;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * What a field points at, when it points at another entity rather than holding a
 * value.
 *
 * <p>
 * A form cannot offer a relationship as a text box: the value is another record's
 * identity, so the control has to be a choice between the records that exist. Which
 * control depends on the cardinality — one target is a picker, many targets are chips.
 * </p>
 *
 * <p>
 * Its own type rather than three more components on the field model, because resolving
 * it needs the relationship vocabulary and nothing else in the view model does — the
 * coupling belongs here, where it is the subject, rather than spread across the model.
 * </p>
 *
 * {@snippet :
 *
 * if (field.link().toOne()) {
 *
 *     // render a picker over the target's records
 * }
 * }
 *
 * @param  kind   which control the field needs.
 * @param  target the target entity's simple name, blank when the field points at nothing.
 * @param  plural the target's path segment, used to name the client's accessors.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record FieldLink(LinkKind kind, String target, String plural) {

    /** The link of a field that points at nothing. */
    public static final FieldLink NONE = new FieldLink(LinkKind.NONE, "", "");

    /**
     * Canonical constructor rejecting absent parts.
     *
     * @param kind   which control the field needs.
     * @param target the target entity's simple name.
     * @param plural the target's path segment.
     */
    public FieldLink {

        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(plural, "plural");
    }

    /**
     * The link a property declares, or {@link #NONE} when it holds a value.
     *
     * <p>
     * The target's name comes from the relationship's own target type rather than from
     * the field name: a field called {@code owner} pointing at {@code Person} has to
     * name Person's client, and the field name says nothing about which entity it
     * reaches.
     * </p>
     *
     * {@snippet :
     *
     * final FieldLink link = FieldLink.of(property);
     * }
     *
     * @param  property the property to resolve.
     * @return          the link, or {@link #NONE}.
     */
    public static FieldLink of(final PropertyDescriptor property) {

        final RelationshipDescriptor relationship = property.relationship();

        if (relationship == null) {

            return NONE;
        }
        final ClassName target = relationship.targetSourceType();
        final String simpleName = target.simpleName();

        if (simpleName.isEmpty()) {

            return NONE;
        }
        final LinkKind kind = switch (relationship.type()) {

            case MANY_TO_ONE, ONE_TO_ONE -> LinkKind.TO_ONE;
            case ONE_TO_MANY, MANY_TO_MANY -> LinkKind.TO_MANY;
        };

        return new FieldLink(kind, simpleName, NamingConventions.pluralize(simpleName.toLowerCase(Locale.ROOT)));
    }

    /**
     * Whether the field points at exactly one other record.
     *
     * @return {@code true} for a to-one relationship.
     */
    public boolean toOne() {

        return kind == LinkKind.TO_ONE;
    }

    /**
     * Whether the field points at any number of other records.
     *
     * @return {@code true} for a to-many relationship.
     */
    public boolean toMany() {

        return kind == LinkKind.TO_MANY;
    }

    /** Which control a linked field needs. */
    public enum LinkKind {

        /** The field holds a value, not a link. */
        NONE,

        /** The field points at one record, so the form offers a picker. */
        TO_ONE,

        /** The field points at many records, so the form offers chips. */
        TO_MANY
    }
}
