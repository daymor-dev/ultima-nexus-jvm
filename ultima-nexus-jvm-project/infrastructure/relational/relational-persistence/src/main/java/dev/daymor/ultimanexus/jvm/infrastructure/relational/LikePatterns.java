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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.Map;

import dev.daymor.ultimanexus.jvm.annotation.Operator;

/**
 * Applies the wildcard shape a pattern operator implies to its search
 * value.
 *
 * <p>
 * The wildcards belong to the operator, not to the value: a
 * {@code CONTAINS} means "%value%" whatever the caller sent. Adding them
 * here rather than trusting the request is what stops a
 * {@code STARTS_WITH} from being widened into an unanchored {@code LIKE}
 * by a value carrying its own wildcard.
 * </p>
 *
 * {@snippet :
 *
 * String pattern = LikePatterns.apply(Operator.CONTAINS, "quay");
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalCriteriaFactory
 * @since  0.9.0
 */
public final class LikePatterns {

    /** The wildcard character a pattern operator pads with. */
    private static final String WILDCARD = "%";

    /** The operators that wildcard only the end of the value. */
    private static final String SUFFIX = "SUFFIX";

    /** The operators that wildcard only the start of the value. */
    private static final String PREFIX = "PREFIX";

    /** The operators that wildcard both sides of the value. */
    private static final String BOTH = "BOTH";

    /** The pattern shape each wildcard operator applies to its value. */
    private static final Map<Operator, String> SHAPES
        = Map.ofEntries(Map.entry(Operator.STARTS_WITH, SUFFIX), Map.entry(Operator.NOT_STARTS_WITH, SUFFIX),
            Map.entry(Operator.I_STARTS_WITH, SUFFIX), Map.entry(Operator.NOT_I_STARTS_WITH, SUFFIX),
            Map.entry(Operator.ENDS_WITH, PREFIX), Map.entry(Operator.NOT_ENDS_WITH, PREFIX),
            Map.entry(Operator.I_ENDS_WITH, PREFIX), Map.entry(Operator.NOT_I_ENDS_WITH, PREFIX),
            Map.entry(Operator.CONTAINS, BOTH), Map.entry(Operator.NOT_CONTAINS, BOTH),
            Map.entry(Operator.I_CONTAINS, BOTH), Map.entry(Operator.NOT_I_CONTAINS, BOTH));

    private LikePatterns() {

        // Not instantiable
    }

    /**
     * Returns the value padded with the wildcards its operator implies.
     *
     * @param  operator the pattern operator.
     * @param  value    the caller's search text.
     * @return          the {@code LIKE} pattern to bind.
     */
    public static String apply(final Operator operator, final String value) {

        final String shape = SHAPES.get(operator);
        final String pattern;

        if (shape == null) {

            pattern = value;
        } else if (SUFFIX.equals(shape)) {

            pattern = value + WILDCARD;
        } else if (PREFIX.equals(shape)) {

            pattern = WILDCARD + value;
        } else {

            pattern = WILDCARD + value + WILDCARD;
        }
        return pattern;
    }
}
