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

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosure;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;

/**
 * Resolves the columns of an exported document against the current
 * caller's field-level read permissions.
 *
 * <p>
 * Field-level restrictions are normally enforced while a response is being
 * serialized to JSON, where omitting one property from an object costs
 * nothing. A tabular document cannot work that way: every row must line up
 * with the header, so a column the caller may not read has to be dropped
 * <strong>once, before the header is written</strong>, and never
 * reconsidered per row. Deciding per row would shift every later value
 * into the wrong column for the rows where the decision differs.
 * </p>
 *
 * <p>
 * This resolver therefore evaluates each candidate property exactly once
 * and returns an ordered, immutable column list: properties the caller may
 * not read at all are absent entirely, properties the caller may read only
 * in redacted form carry the mask to apply, and the rest are disclosed
 * unchanged. Renderers write that list verbatim and never repeat the
 * decision.
 * </p>
 *
 * {@snippet :
 * ExportColumns columns = new ExportColumns(fieldDisclosureDecisions);
 *
 * List<ExportColumn> resolved = columns.resolve(CompanyDto.class, List.of("name", "email", "taxId"));
 *
 * // "taxId" is absent when the caller may not read it at all.
 * resolved.forEach(column -> System.out.println(column.header()));
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportColumn
 * @see    FieldDisclosureDecisions
 * @since  0.9.0
 */
public class ExportColumns {

    /** The shared decision point consulted for every candidate property. */
    private final FieldDisclosureDecisions decisions;

    /**
     * Creates a resolver deciding disclosure through the shared
     * field-disclosure seam.
     *
     * {@snippet :
     *
     * ExportColumns columns = new ExportColumns(fieldDisclosureDecisions);
     * }
     *
     * @param fieldDisclosureDecisions The shared decision point consulted
     *                                 for every candidate property.
     */
    public ExportColumns(final FieldDisclosureDecisions fieldDisclosureDecisions) {

        this.decisions = Objects.requireNonNull(fieldDisclosureDecisions, "fieldDisclosureDecisions");
    }

    /**
     * Resolves the exportable columns for the given properties, using each
     * property name as its own header label.
     *
     * {@snippet :
     *
     * List<ExportColumn> resolved = columns.resolve(CompanyDto.class, List.of("name", "email"));
     * }
     *
     * @param  dtoType    The DTO type whose field restrictions apply.
     * @param  properties The candidate property names, in document order.
     * @return            The readable columns, in the order given, without
     *                    the ones the caller may not read.
     */
    public List<ExportColumn> resolve(final Class<?> dtoType, final List<String> properties) {

        return resolve(dtoType, properties, properties);
    }

    /**
     * Resolves the exportable columns for the given properties with
     * explicit header labels.
     *
     * <p>
     * The two lists are positional: the header at index {@code i} labels
     * the property at index {@code i}. Both are read once, and the returned
     * list preserves their order so the document stays deterministic across
     * runs.
     * </p>
     *
     * {@snippet :
     *
     * List<String> names = List.of("name", "email");
     *
     * List<String> labels = List.of("Name", "Email");
     *
     * List<ExportColumn> resolved = columns.resolve(CompanyDto.class, names, labels);
     * }
     *
     * @param  dtoType                  The DTO type whose field
     *                                  restrictions apply.
     * @param  properties               The candidate property names, in
     *                                  document order.
     * @param  headers                  The header label for each property,
     *                                  positionally aligned.
     * @return                          The readable columns, in the order
     *                                  given, without the ones the caller
     *                                  may not read.
     * @throws IllegalArgumentException When the two lists differ in size.
     */
    public
        List<ExportColumn> resolve(final Class<?> dtoType, final List<String> properties, final List<String> headers) {

        Objects.requireNonNull(dtoType, "dtoType");
        Objects.requireNonNull(properties, "properties");
        Objects.requireNonNull(headers, "headers");

        if (properties.size() != headers.size()) {

            throw new IllegalArgumentException("properties and headers must have the same size, but were "
                + properties.size()
                + " and "
                + headers.size());
        }

        final List<ExportColumn> resolved = new ArrayList<>(properties.size());

        for (int i = 0; i < properties.size(); i++) {

            final String property = properties.get(i);
            final FieldDisclosure disclosure = decisions.decide(dtoType, property);

            if (disclosure == FieldDisclosure.HIDDEN) {

                continue;
            }

            if (disclosure == FieldDisclosure.MASKED) {

                final MaskStrategy mask = decisions.maskOf(dtoType, property);

                if (mask != null) {

                    resolved.add(ExportColumn.masked(property, headers.get(i), mask));
                    continue;
                }
            }

            resolved.add(ExportColumn.visible(property, headers.get(i)));
        }

        return Collections.unmodifiableList(resolved);
    }
}
