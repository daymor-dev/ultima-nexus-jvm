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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Resolves two aliased {@code String} attributes of one annotation on a
 * language-neutral declaration.
 *
 * <p>
 * The named attribute takes precedence over {@code value()}, so a declaration
 * that writes both reads the more explicit one. Writing both to differing
 * values is reported: the pair is documented as interchangeable, so a
 * disagreement means one of the two is being silently ignored.
 * </p>
 *
 * {@snippet :
 *
 * String path = SourceAliasReader.readString(annotation, "value", "path", "", environment, sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceAliasReader {

    private SourceAliasReader() {

        // Not instantiable
    }

    /**
     * Resolves two aliased {@code String} attributes from an annotation.
     *
     * {@snippet :
     *
     * String path = SourceAliasReader.readString(annotation, "value", "path", "", environment, sourceType);
     * }
     *
     * @param  annotation   the annotation to read from.
     * @param  firstName    the first attribute name (typically
     *                      {@code "value"}).
     * @param  secondName   the second attribute name (typically the named
     *                      alias, which wins when both are written).
     * @param  defaultValue the value meaning "not written".
     * @param  environment  the diagnostic sink used to report a disagreement.
     * @param  element      the declaration the diagnostic is attached to.
     * @return              the resolved value.
     */
    public static String readString(
        final SourceAnnotation annotation, final String firstName, final String secondName, final String defaultValue,
        final SourceEnvironment environment, final SourceElement element) {

        final String first = annotation.stringValue(firstName).orElse(defaultValue);
        final String second = annotation.stringValue(secondName).orElse(defaultValue);
        final boolean firstSet = !first.equals(defaultValue);
        final boolean secondSet = !second.equals(defaultValue);

        if (firstSet && secondSet && !first.equals(second)) {

            final String message = "'"
                + firstName
                + "' and '"
                + secondName
                + "' are aliases — they must have the same value when both are set."
                + " Found: "
                + firstName
                + "=\""
                + first
                + "\", "
                + secondName
                + "=\""
                + second
                + "\".";
            environment.error(message, element);
        }

        if (secondSet) {

            return second;
        }

        if (firstSet) {

            return first;
        }
        return defaultValue;
    }
}
