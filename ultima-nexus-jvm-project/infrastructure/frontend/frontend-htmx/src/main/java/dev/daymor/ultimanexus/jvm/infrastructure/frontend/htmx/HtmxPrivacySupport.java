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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPrivacyAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.SubjectRowView;

/**
 * Builds the htmx model for the page showing what is held about a data
 * subject.
 *
 * <p>
 * Kept apart from the general view support because a privacy page answers a
 * person's request rather than rendering an entity, and because the generic
 * support already carries the whole CRUD, content, and history surface.
 * </p>
 *
 * {@snippet :
 *
 * model.addAllAttributes(HtmxPrivacySupport.privacyModel("Subject data", "/ui/customers", accessor, subjectId));
 * }
 *
 * @author Malcolm Rozé
 * @see    HtmxViewSupport
 * @since  0.9.0
 */
public final class HtmxPrivacySupport {

    /** The Thymeleaf view name of the data-subject privacy fragment. */
    public static final String PRIVACY_VIEW = "ultima-nexus-frontend/privacy";

    /** The model key carrying the page title. */
    private static final String TITLE_KEY = "title";

    /** The model key carrying the route base the page links back to. */
    private static final String BASE_PATH_KEY = "basePath";

    /** The model key carrying the rendered rows. */
    private static final String ROWS_KEY = "rows";

    private HtmxPrivacySupport() {

        // Not instantiable
    }

    /**
     * Builds the model for the privacy fragment showing everything held
     * about one data subject.
     *
     * @param  title     the page title.
     * @param  basePath  the route base the page links back to.
     * @param  accessor  the neutral subject-data read.
     * @param  subjectId the data subject's identifier.
     * @return           the Thymeleaf model.
     */
    public static Map<String, Object> privacyModel(
        final String title, final String basePath, final FrontendPrivacyAccessor accessor, final String subjectId) {

        final List<Map<String, Object>> rows = new ArrayList<>();

        for (final SubjectRowView row: accessor.findSubjectData(subjectId)) {

            rows.add(subjectRow(row));
        }
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(TITLE_KEY, title);
        model.put(BASE_PATH_KEY, basePath);
        model.put(ROWS_KEY, rows);
        return model;
    }

    private static Map<String, Object> subjectRow(final SubjectRowView row) {

        final Map<String, Object> rendered = new LinkedHashMap<>();
        rendered.put("entityType", row.entityType());
        rendered.put("entityId", row.entityId());
        rendered.put("values", renderValues(row));
        return rendered;
    }

    private static String renderValues(final SubjectRowView row) {

        final StringBuilder rendered = new StringBuilder();

        for (final Map.Entry<String, @Nullable Object> entry: row.values().entrySet()) {

            if (!rendered.isEmpty()) {

                rendered.append(", ");
            }
            rendered.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return rendered.toString();
    }
}
