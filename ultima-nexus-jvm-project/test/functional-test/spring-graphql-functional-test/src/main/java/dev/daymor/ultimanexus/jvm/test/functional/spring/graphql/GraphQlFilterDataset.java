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

package dev.daymor.ultimanexus.jvm.test.functional.spring.graphql;

import java.util.List;

/**
 * The values one test seeds: two rows sharing a prefix, and one outside it.
 *
 * @param  prefix the prefix the first two rows share.
 * @param  other  the third row's value, sharing nothing with the prefix.
 * @param  ids    the identifiers of the seeded rows.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record GraphQlFilterDataset(String prefix, String other, List<String> ids) {

    /** Suffix of the first prefixed row's value. */
    static final String ALPHA_SUFFIX = "a";

    /** Suffix of the second prefixed row's value. */
    static final String BETA_SUFFIX = "b";

    /**
     * Defensively copies the identifiers.
     *
     * @param prefix the prefix the first two rows share.
     * @param other  the third row's value.
     * @param ids    the identifiers of the seeded rows.
     */
    GraphQlFilterDataset {

        ids = List.copyOf(ids);
    }

    /**
     * Returns the first prefixed row's value.
     *
     * @return the value.
     */
    String alpha() {

        return prefix + ALPHA_SUFFIX;
    }
}
