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

package dev.daymor.ultimanexus.jvm.processor.common.validate;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Validates relationship configurations and emits compile-time
 * warnings for features that don't apply to the relationship
 * type or for incompatible attribute combinations.
 *
 * <p>
 * This validator is called by both {@code StackProcessor}
 * (Tier 2) and {@code ApplicationProcessor} (Tier 3) after
 * property extraction to provide early feedback to the user.
 * </p>
 *
 * {@snippet :
 * RelationshipValidator.validate(properties, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RelationshipValidator {

    /** ManyToMany type name for warnings. */
    private static final String M2M = "MANY_TO_MANY";

    private RelationshipValidator() {}

    /**
     * Validates all relationship properties and emits
     * compile-time warnings for ignored or incompatible
     * features.
     *
     * @param properties  the extracted properties
     * @param type        the annotated declaration
     * @param environment the host compiler services
     */
    public static void validate(
        final List<PropertyDescriptor> properties, final SourceType type, final SourceEnvironment environment) {

        for (final PropertyDescriptor property: properties) {

            if (!property.isRelationship()) {

                continue;
            }

            final RelationshipDescriptor rel = property.relationship();

            for (final String warning: collectWarnings(rel, OwningSideLookup.serves(type, property.fieldName(), rel))) {

                environment.note(property.fieldName() + ": " + warning, type);
            }
        }
    }

    /**
     * Returns the properties with every collection read no owning side serves
     * taken off, so the metadata claims only the endpoints the stack generates.
     *
     * <p>
     * {@link #validate} reports such a read as generating nothing; everything
     * built from the metadata afterwards — the typed client, the frontends,
     * GraphQL — must then not offer it, or a caller would reach an endpoint
     * that answers {@code 404}.
     * </p>
     *
     * {@snippet :
     *
     * List<PropertyDescriptor> honest = RelationshipValidator.served(properties, source);
     * }
     *
     * @param  properties the entity's properties.
     * @param  type       the source type declaring them.
     * @return            the properties, in order, without unserved collection reads.
     */
    public static List<PropertyDescriptor> served(final List<PropertyDescriptor> properties, final SourceType type) {

        return properties.stream().map(property -> servedOnly(property, type)).toList();
    }

    private static PropertyDescriptor servedOnly(final PropertyDescriptor property, final SourceType type) {

        if (!property.isRelationship()) {

            return property;
        }
        final RelationshipDescriptor rel = property.relationship();

        if (generatesCollectionReads(rel) || OwningSideLookup.serves(type, property.fieldName(), rel)) {

            return property;
        }
        final RelationshipDescriptor honest = new RelationshipDescriptor(rel.kind(), rel.mapping(), rel.persistence(),
            rel.codegen().withoutCollectionReads(), rel.targetAccess());
        return new PropertyDescriptor(property.fieldName(), property.type(), property.annotations(), property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), honest);
    }

    /**
     * Collects all warnings for a relationship descriptor whose owning side,
     * if it has one, is not known.
     *
     * @param  rel the relationship descriptor
     * @return     the list of warning messages
     */
    static List<String> collectWarnings(final RelationshipDescriptor rel) {

        return collectWarnings(rel, false);
    }

    /**
     * Collects all warnings for a relationship descriptor.
     *
     * @param  rel    the relationship descriptor
     * @param  served whether the owning side exists to serve a read this
     *                inverse side declares
     * @return        the list of warning messages
     */
    static List<String> collectWarnings(final RelationshipDescriptor rel, final boolean served) {

        final List<String> warnings = new ArrayList<>();
        validateGenerateFeatures(rel, warnings);

        if (!served) {

            validateInverseReads(rel, warnings);
        }
        validateJpaAttributes(rel, warnings);
        validatePatchable(rel, warnings);
        return warnings;
    }

    private static void validateGenerateFeatures(final RelationshipDescriptor rel, final List<String> warnings) {

        final RelationshipDescriptor.Type type = rel.type();

        if (rel.link() && type != RelationshipDescriptor.Type.MANY_TO_MANY) {

            warnings.add(ignored("LINK", M2M, type));
        }

        if (rel.subResource() && type != RelationshipDescriptor.Type.MANY_TO_ONE) {

            warnings.add(ignored("SUB_RESOURCE", "MANY_TO_ONE", type));
        }
    }

    // FIND and COUNT on an inverse collection are served by the owning side, from the key it holds.
    // Where no owning field points back, they generate nothing — and silence would let the endpoint
    // answer 404 with no compile-time signal that the declaration was inert.
    private static void validateInverseReads(final RelationshipDescriptor rel, final List<String> warnings) {

        if (generatesCollectionReads(rel)) {

            return;
        }
        warnings.add(declaredReads(rel) + inertReadAdvice(rel.type()));
    }

    // True when nothing was declared, when the target is not a collection at all, or when this IS the
    // owning many-to-many side -- the three cases where the declaration is either absent or honoured.
    private static boolean generatesCollectionReads(final RelationshipDescriptor rel) {

        final boolean nothingDeclared = !rel.find() && !rel.count();
        final boolean owningManyToMany
            = rel.type() == RelationshipDescriptor.Type.MANY_TO_MANY && rel.mappedBy().isEmpty();

        return nothingDeclared || !rel.isCollection() || owningManyToMany;
    }

    private static String inertReadAdvice(final RelationshipDescriptor.Type type) {

        if (type == RelationshipDescriptor.Type.MANY_TO_MANY) {

            return " generates no endpoint: the read is served by the owning side of the @MANY_TO_MANY, the"
                + " field mappedBy names, and no such field on the related type points back here. Declare it"
                + " there — the side holding the join table.";
        }

        return " generates no endpoint on @"
            + type
            + ": the read is served by the @MANY_TO_ONE field mappedBy names on the related type, which holds"
            + " the foreign key, and no such field points back here. Declare it there, or name it in mappedBy.";
    }

    private static String declaredReads(final RelationshipDescriptor rel) {

        if (rel.find() && rel.count()) {

            return "FIND and COUNT";
        }

        if (rel.find()) {

            return "FIND";
        }

        return "COUNT";
    }

    private static void validatePatchable(final RelationshipDescriptor rel, final List<String> warnings) {

        if (!rel.patchable()) {

            return;
        }
        final RelationshipDescriptor.Type type = rel.type();

        if (rel.isToOne()) {

            warnings.add("patchable=true is a no-op on to-one relationships — singular FK swap"
                + " via PATCH is always supported regardless of this flag");
            return;
        }

        if (rel.orphanRemoval()) {

            warnings.add("patchable=true on @"
                + type
                + "(orphanRemoval=true) is destructive: a wholesale-replace PATCH will DELETE"
                + " the orphaned children themselves from the database, not just unlink them."
                + " Drop orphanRemoval or remove patchable to make the contract explicit.");
        }
    }

    private static void validateJpaAttributes(final RelationshipDescriptor rel, final List<String> warnings) {

        final RelationshipDescriptor.Type type = rel.type();

        if (rel.joinTable() && type != RelationshipDescriptor.Type.MANY_TO_MANY) {

            warnings.add(ignored("joinTable", M2M, type));
        }

        if (rel.orphanRemoval()
            && (type == RelationshipDescriptor.Type.MANY_TO_ONE || type == RelationshipDescriptor.Type.MANY_TO_MANY)) {

            warnings.add("orphanRemoval is not supported on @" + type);
        }

        if (!rel.joinColumn().isEmpty() && rel.isCollection()) {

            warnings.add("joinColumn is only meaningful on the"
                + " owning side (@ManyToOne / @OneToOne),"
                + " ignored on @"
                + type);
        }
    }

    private static
        String ignored(final String feature, final String expected, final RelationshipDescriptor.Type actual) {

        return feature + " is only supported on @" + expected + ", ignored on @" + actual;
    }
}
