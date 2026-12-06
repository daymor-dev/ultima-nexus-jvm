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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the nested {@code @EntityConfig} of a generator annotation off a
 * language-neutral type.
 *
 * <p>
 * The same nested configuration reaches every generation tier — the entity, the
 * stack, and the application defaults — so reading it in one place is what keeps
 * the three tiers agreeing on a table name, a suffix, or an inheritance
 * strategy.
 * </p>
 *
 * {@snippet :
 *
 * ResolvedConfig config = SourceEntityConfigReader.read(type, STACK_FQN, "entity");
 *
 * String tableName = config.tableName();
 * }
 *
 * @author Malcolm Rozé
 * @see    ResolvedConfig
 * @since  0.9.0
 */
public final class SourceEntityConfigReader {

    /** The attribute name that aliases the named configuration attribute. */
    private static final String VALUE_ATTR = "value";

    /** The sentinel a {@code Class}-valued attribute carries when unset. */
    private static final String VOID_FQN = "java.lang.Void";

    /** The {@code inheritance} attribute holding the nested strategy config. */
    private static final String INHERITANCE_ATTR = "inheritance";

    private SourceEntityConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the nested {@code @EntityConfig} from the named attribute of the
     * given generator annotation.
     *
     * <p>
     * When the named attribute carries nothing, the {@code value} alias is read
     * instead, so an annotation exposing the configuration under either name
     * resolves identically.
     * </p>
     *
     * @param  type           the annotated type
     * @param  annotationFqn  the generator annotation's fully qualified name
     * @param  configAttrName the attribute holding the nested configuration
     * @return                the resolved configuration, or its defaults when
     *                        the annotation or the attribute is absent
     */
    public static ResolvedConfig read(final SourceType type, final String annotationFqn, final String configAttrName) {

        return type.annotation(annotationFqn)
            .flatMap(parent -> nestedConfig(parent, configAttrName))
            .map(SourceEntityConfigReader::extract)
            .orElse(ResolvedConfig.DEFAULTS);
    }

    private static Optional<SourceAnnotation> nestedConfig(final SourceAnnotation parent, final String configAttrName) {

        final Optional<SourceAnnotation> named = parent.annotationValue(configAttrName);

        if (named.isPresent() || VALUE_ATTR.equals(configAttrName)) {

            return named;
        }
        return parent.annotationValue(VALUE_ATTR);
    }

    private static ResolvedConfig extract(final SourceAnnotation config) {

        final NamingValues naming = new NamingValues(string(config, "tableName"), string(config, "entitySuffix"),
            string(config, "packageName"));
        final PersistenceFlags flags
            = PersistenceFlags.of(flag(config, "versioned"), flag(config, "auditable"), flag(config, "softDelete"));
        final Optional<SourceAnnotation> inheritance = config.annotationValue(INHERITANCE_ATTR);

        return new ResolvedConfig(naming, flags,
            new InheritanceInfo(inheritance.flatMap(nested -> nested.enumValue("strategy")).orElse(""),
                inheritance.map(nested -> string(nested, "discriminatorColumn")).orElse(""),
                inheritance.map(nested -> string(nested, "discriminatorValue")).orElse("")),
            inheritance.map(SourceEntityConfigReader::parentFqn).orElse(""));
    }

    private static String parentFqn(final SourceAnnotation inheritance) {

        final String parent = inheritance.classValue("parent").orElse("");

        if (VOID_FQN.equals(parent)) {

            return "";
        }
        return parent;
    }

    private static String string(final SourceAnnotation annotation, final String attribute) {

        return annotation.stringValue(attribute).orElse("");
    }

    private static boolean flag(final SourceAnnotation annotation, final String attribute) {

        return annotation.booleanValue(attribute).orElse(false);
    }
}
