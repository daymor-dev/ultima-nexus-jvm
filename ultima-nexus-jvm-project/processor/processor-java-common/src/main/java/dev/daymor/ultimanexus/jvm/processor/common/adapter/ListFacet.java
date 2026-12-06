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

import java.util.Objects;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * One filter a generated list offers: a field the viewer narrows the list by, choosing any number of its values.
 *
 * <p>
 * A facet is OR within itself — a track tagged with any of the chosen tags — and AND across facets, which is how the
 * filter request the list sends combines its parameters. Each facet is one {@code IN} parameter of that request, so
 * the list filters on the server through the same endpoint and typed client every other caller uses.
 * </p>
 *
 * {@snippet :
 *
 * for (ListFacet facet: ListFacets.resolve(view, servable).facets()) {
 *
 *     String parameter = facet.parameter(); // "tagsIdIn"
 * }
 * }
 *
 * @param  field     the field the list is filtered by.
 * @param  kind      what the field's values are, which decides where the choices come from.
 * @param  parameter the filter request's {@code IN} parameter the chosen values travel in.
 * @param  valueType the type of one chosen value: the enum, or the related entity's identifier.
 * @author           Malcolm Rozé
 * @see              ListFacets
 * @since            0.9.0
 */
public record ListFacet(FrontendFieldModel field, Kind kind, String parameter, TypeName valueType) {

    /**
     * Canonical constructor rejecting absent parts.
     *
     * @param field     the field the list is filtered by.
     * @param kind      what the field's values are.
     * @param parameter the filter request's parameter.
     * @param valueType the type of one chosen value.
     */
    public ListFacet {

        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(parameter, "parameter");
        Objects.requireNonNull(valueType, "valueType");
    }

    /**
     * The filter path the chosen values are matched on: the field itself for an enum, the related row's identifier
     * for a relationship.
     *
     * @return the dotted path, such as {@code severity} or {@code team.id}.
     */
    public String path() {

        if (kind == Kind.ENUM) {

            return field.name();
        }
        return field.name() + ".id";
    }

    /**
     * Whether the choices are rows of another entity, listed at runtime and labelled by their
     * {@code @UiField(optionLabel)}.
     *
     * @return {@code true} for a relationship facet.
     */
    public boolean related() {

        return kind != Kind.ENUM;
    }

    /**
     * What a facet's values are.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Kind {

        /** The constants of an enum field, known when the code is generated. */
        ENUM,

        /** The rows a to-one relationship may point at, filtered through its foreign key. */
        TO_ONE,

        /** The rows a to-many relationship may hold, filtered through the collection's elements. */
        TO_MANY
    }
}
