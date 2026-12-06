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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Prunes a resolved queryable-property list against the entity's declared
 * include and exclude lists, from a language-neutral source model.
 *
 * <p>
 * Both lists name top-level properties only. A sub-path inherits the decision
 * made for the property it hangs off, so excluding a relationship removes every
 * path traversing it without the user restating each one.
 * </p>
 *
 * {@snippet :
 *
 * SourceQueryableFieldsFilter.apply(properties, queryable);
 * }
 *
 * @author Malcolm Rozé
 * @see    SourceQueryConfigResolver
 * @since  0.9.0
 */
final class SourceQueryableFieldsFilter {

    /** The nested annotation carrying the include and exclude lists. */
    private static final String FIELDS_ATTR = "fields";

    /** The whitelist attribute. */
    private static final String INCLUDE_ATTR = "include";

    /** The blacklist attribute. */
    private static final String EXCLUDE_ATTR = "exclude";

    private SourceQueryableFieldsFilter() {

        // Not instantiable
    }

    /**
     * Applies the entity's include and exclude lists to the resolved
     * properties, mutating the list in place.
     *
     * @param properties the resolved properties, pruned in place
     * @param queryable  the entity's query annotation
     */
    static void apply(final List<QueryableProperty> properties, final SourceAnnotation queryable) {

        queryable.annotationValue(FIELDS_ATTR).ifPresent(fields -> {

            applyIncludeWhitelist(properties, fields.stringArrayValue(INCLUDE_ATTR));
            applyExcludeBlacklist(properties, fields.stringArrayValue(EXCLUDE_ATTR));
        });
    }

    private static void applyIncludeWhitelist(final List<QueryableProperty> properties, final List<String> include) {

        if (include.isEmpty()) {

            return;
        }
        final Set<String> allowed = new LinkedHashSet<>(include);
        properties.removeIf(property -> !allowed.contains(topLevelOf(property.dottedPath())));
    }

    private static void applyExcludeBlacklist(final List<QueryableProperty> properties, final List<String> exclude) {

        if (exclude.isEmpty()) {

            return;
        }
        final Set<String> denied = new LinkedHashSet<>(exclude);
        properties.removeIf(property -> denied.contains(topLevelOf(property.dottedPath())));
    }

    private static String topLevelOf(final String path) {

        final int dot = path.indexOf('.');

        if (dot < 0) {

            return path;
        }
        return path.substring(0, dot);
    }
}
