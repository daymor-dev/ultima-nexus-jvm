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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Reads a {@code @GenerateFrontend} annotation into a neutral
 * {@link FrontendDirective}, from a language-neutral source model.
 *
 * <p>
 * An unwritten data-access strategy resolves to the service binding, which is
 * the mono-repo shape a frontend gets when it names no backend of its own.
 * </p>
 *
 * {@snippet :
 *
 * FrontendDirective directive = SourceFrontendDirectiveReader.read(annotation);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendDirective
 * @see    SourceAdapterPlanReader
 * @since  0.9.0
 */
public final class SourceFrontendDirectiveReader {

    /** The {@code @GenerateFrontend} route attribute name. */
    private static final String ROUTE_ATTR = "route";

    /** The {@code @GenerateFrontend} data-access attribute name. */
    private static final String DATA_ACCESS_ATTR = "dataAccess";

    /** The {@code @GenerateFrontend} backends attribute name. */
    private static final String BACKENDS_ATTR = "backends";

    /** The {@code @GenerateFrontend} live attribute name. */
    private static final String LIVE_ATTR = "live";

    /** The {@code @GenerateFrontend} offline attribute name. */
    private static final String OFFLINE_ATTR = "offline";

    /** The {@code @GenerateFrontend} queue-only attribute name. */
    private static final String QUEUE_ONLY_ATTR = "queueOnly";

    /** The {@code @GenerateFrontend} screens attribute name. */
    private static final String SCREENS_ATTR = "screens";

    /** The default data-access strategy when the attribute is unwritten. */
    private static final String DEFAULT_DATA_ACCESS = "SERVICE";

    /** The {@code @ListView} columns attribute name. */
    private static final String COLUMNS_ATTR = "columns";

    /** The {@code @ListView} sortable attribute name. */
    private static final String SORTABLE_ATTR = "sortable";

    /** The {@code @ListView} filterable attribute name. */
    private static final String FILTERABLE_ATTR = "filterable";

    /** The {@code @ListView} page-size attribute name. */
    private static final String PAGE_SIZE_ATTR = "pageSize";

    /** The {@code @DetailView} and {@code @Step} fields attribute name. */
    private static final String FIELDS_ATTR = "fields";

    /** The {@code @ListView} layout attribute name. */
    private static final String LAYOUT_ATTR = "layout";

    /** The {@code @Wizard} steps attribute name. */
    private static final String STEPS_ATTR = "steps";

    /** The {@code @Step} title attribute name. */
    private static final String TITLE_ATTR = "title";

    private SourceFrontendDirectiveReader() {

        // Not instantiable
    }

    /**
     * Reads the {@code @GenerateFrontend} annotation into a neutral directive.
     *
     * @param  annotation the {@code @GenerateFrontend} annotation.
     * @return            the neutral directive.
     */
    public static FrontendDirective read(final SourceAnnotation annotation) {

        return FrontendDirective
            .of(annotation.stringValue(ROUTE_ATTR).orElse(""),
                annotation.enumValue(DATA_ACCESS_ATTR).orElse(DEFAULT_DATA_ACCESS),
                annotation.stringArrayValue(BACKENDS_ATTR), annotation.booleanValue(LIVE_ATTR).orElse(Boolean.FALSE),
                annotation.booleanValue(OFFLINE_ATTR).orElse(Boolean.FALSE))
            .withQueueOnly(annotation.booleanValue(QUEUE_ONLY_ATTR).orElse(Boolean.FALSE))
            .withScreens(annotation.booleanValue(SCREENS_ATTR).orElse(Boolean.TRUE));
    }

    /**
     * Reads a {@code @ListView} annotation onto an existing view shape.
     *
     * <p>
     * The directive is taken rather than created because the two view
     * annotations are independent of {@code @GenerateFrontend} and of each
     * other: an entity may declare any of them in any order, and whichever is
     * read last must not discard what the others stated.
     * </p>
     *
     * @param  annotation the {@code @ListView} annotation.
     * @param  directive  the frontend directive read so far, or {@code null}
     *                    when {@code @GenerateFrontend} has not been read yet.
     * @return            the directive with the list view applied.
     */
    public static
        FrontendDirective readList(final SourceAnnotation annotation, final @Nullable FrontendDirective directive) {

        final FrontendViewShape shape = shapeOf(directive);
        return shaped(directive,
            new FrontendViewShape(annotation.stringArrayValue(COLUMNS_ATTR), annotation.stringArrayValue(SORTABLE_ATTR),
                annotation.stringArrayValue(FILTERABLE_ATTR), annotation.intValue(PAGE_SIZE_ATTR).orElse(0),
                shape.detail(), shape.steps(),
                annotation.enumValue(LAYOUT_ATTR).orElse(FrontendViewShape.TABLE_LAYOUT)));
    }

    /**
     * Reads a {@code @DetailView} annotation onto an existing view shape.
     *
     * @param  annotation the {@code @DetailView} annotation.
     * @param  directive  the frontend directive read so far, or {@code null}
     *                    when {@code @GenerateFrontend} has not been read yet.
     * @return            the directive with the detail view applied.
     */
    public static
        FrontendDirective readDetail(final SourceAnnotation annotation, final @Nullable FrontendDirective directive) {

        final FrontendViewShape shape = shapeOf(directive);
        return shaped(directive, new FrontendViewShape(shape.columns(), shape.sortable(), shape.filterable(),
            shape.pageSize(), annotation.stringArrayValue(FIELDS_ATTR), shape.steps(), shape.layout()));
    }

    /**
     * Reads a {@code @Wizard} annotation onto an existing frontend directive.
     *
     * @param  annotation the {@code @Wizard} annotation.
     * @param  directive  the frontend directive read so far, or {@code null}
     *                    when {@code @GenerateFrontend} has not been read yet.
     * @return            the directive with the wizard applied.
     */
    public static
        FrontendDirective readWizard(final SourceAnnotation annotation, final @Nullable FrontendDirective directive) {

        final FrontendViewShape shape = shapeOf(directive);
        final List<FrontendStep> steps = new ArrayList<>();

        for (final SourceAnnotation step: annotation.annotationArrayValue(STEPS_ATTR)) {

            steps.add(new FrontendStep(step.stringValue(TITLE_ATTR).orElse(""), step.stringArrayValue(FIELDS_ATTR)));
        }

        return shaped(directive, new FrontendViewShape(shape.columns(), shape.sortable(), shape.filterable(),
            shape.pageSize(), shape.detail(), steps, shape.layout()));
    }

    // A view annotation may be read before @GenerateFrontend, so the shape is parked on a
    // frontend-less directive until the real one arrives and adopts it.
    private static FrontendViewShape shapeOf(final @Nullable FrontendDirective directive) {

        if (directive == null) {

            return FrontendViewShape.UNSTATED;
        }

        return directive.shape();
    }

    private static
        FrontendDirective shaped(final @Nullable FrontendDirective directive, final FrontendViewShape shape) {

        if (directive == null) {

            return FrontendDirective.of("", DEFAULT_DATA_ACCESS, List.of(), false, false).withShape(shape);
        }

        return directive.withShape(shape);
    }
}
