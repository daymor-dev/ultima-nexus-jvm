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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourceEntityTypeNameResolver;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig.ReadGrantConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceOwnershipConfigReader;
import dev.daymor.ultimanexus.jvm.processor.java.r2dbc.R2dbcReferenceKeys;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the {@code @OwnedBy(readableVia = ...)} grants of an entity against the grant entities they name.
 *
 * <p>
 * A grant is declared with a class and three property names; the runtime lookup needs the grant entity's
 * persistence type and the names of the properties on it. This resolves both, and refuses with an error naming
 * the declaration a grant entity that is not a type of the compilation, a property that does not exist, a target
 * that is not a to-one reference to the owned entity and a status value the status enum does not declare.
 * </p>
 *
 * {@snippet :
 *
 * Optional<List<ReadGrantResolver.Resolved>> grants = ReadGrantResolver.resolve(metadata, origin, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReadGrantResolver {

    /** The prefix every message starts with. */
    private static final String PREFIX = "@OwnedBy(readableVia = @ReadGrant(entity = ";

    /** The package of the platform types, whose properties are scalars. */
    private static final String JAVA_PACKAGE = "java.";

    private ReadGrantResolver() {

        // Not instantiable
    }

    /**
     * Resolves every grant of the entity.
     *
     * @param  metadata    the owned entity.
     * @param  origin      the declaration errors are reported against.
     * @param  environment the compilation, used to find the grant entities and to report.
     * @return             the resolved grants, empty when any grant was refused.
     */
    static Optional<List<Resolved>> resolve(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final List<Resolved> resolved = new ArrayList<>();
        final Store store = Store.of(metadata);

        for (final ReadGrantConfig grant: metadata.ownership().readGrants()) {

            final Optional<Resolved> one = resolveOne(metadata, store, grant, origin, environment);

            if (one.isEmpty()) {

                return Optional.empty();
            }
            resolved.add(one.get());
        }
        return Optional.of(resolved);
    }

    @SuppressWarnings({
        "checkstyle:ReturnCount", "PMD.CyclomaticComplexity"
    })
    private static Optional<Resolved> resolveOne(
        final EntityMetadata metadata, final Store store, final ReadGrantConfig grant, final SourceElement origin,
        final SourceEnvironment environment) {

        final Optional<SourceType> found = environment.findType(grant.entity());

        if (grant.entity().isEmpty() || found.isEmpty()) {

            return refuse(PREFIX + grant.entity() + ".class) names no entity of this compilation", origin, environment);
        }
        final SourceType type = found.get();
        final String name = type.simpleName();
        final Optional<SourceProperty> target = property(type, grant.targetProperty());

        if (target.isEmpty()) {

            return refuse(missing(name, "targetProperty", grant.targetProperty()), origin, environment);
        }
        final String ownedType = metadata.sourceTypeName().canonicalName();

        if (!ownedType.equals(target.get().type().qualifiedName())) {

            return refuse(PREFIX
                + name
                + ".class, targetProperty = \""
                + grant.targetProperty()
                + "\") must name a "
                + "to-one reference to "
                + metadata.entitySimpleName()
                + ", the owned entity: the property is of type "
                + target.get().type().qualifiedName(), origin, environment);
        }

        if (property(type, grant.subjectProperty()).isEmpty()) {

            return refuse(missing(name, "subjectProperty", grant.subjectProperty()), origin, environment);
        }

        if (!conditionHolds(type, grant)) {

            return refuse(PREFIX
                + name
                + ".class, whenProperty = \""
                + grant.whenProperty()
                + "\", whenValues = "
                + grant.whenValues()
                + ")) needs a whenProperty declared on "
                + name
                + " and at least one whenValue, "
                + "and every value must be a constant when the property is an enum", origin, environment);
        }

        final Optional<String> previewProblem = previewProblem(metadata, type, grant);

        if (previewProblem.isPresent()) {

            return refuse(PREFIX + name + ".class)) " + previewProblem.get(), origin, environment);
        }

        if (!store.persists(type, environment.options())) {

            return refuse(PREFIX
                + name
                + ".class)) names an entity that is not stored by @"
                + store.annotation()
                + ", the store of "
                + metadata.entitySimpleName()
                + ": the grants are read from the grant entity's table through the same store. The grant entity "
                + "takes the build's default backend (the "
                + DefaultPersistence.OPTION
                + " processor option, "
                + DefaultPersistence.from(environment.options()).name()
                + " here) unless it names another with its own @Persist* annotation: annotate "
                + name
                + " with @"
                + store.annotation()
                + ", or set the default to that store", origin, environment);
        }

        final OwnershipConfig issuer = SourceOwnershipConfigReader.read(type);

        if (!issuer.enabled() || issuer.derived()) {

            return refuse(PREFIX
                + name
                + ".class)) names an entity that declares no @OwnedBy of its own: a grant "
                + "counts only when its owner, who issued it, owns the row it opens, and only a directly owned "
                + "grant entity has an owner to check", origin, environment);
        }

        return Optional.of(store.resolved(metadata, type, grant, issuer));
    }

    // A to-one owner is stored as the key of the related row; a scalar owner under its own name.
    private static String persistenceName(final SourceType type, final String property) {

        final boolean scalar
            = property(type, property).map(found -> found.type().qualifiedName().startsWith(JAVA_PACKAGE)).orElse(true);

        if (scalar) {

            return property;
        }
        return R2dbcReferenceKeys.keyName(property);
    }

    private static String ownerOf(final EntityMetadata metadata) {

        final String owner = metadata.ownership().ownerProperty();

        if (metadata.ownerIsRelationship()) {

            return R2dbcReferenceKeys.keyName(owner);
        }
        return owner;
    }

    private static Optional<String> previewProblem(
        final EntityMetadata metadata, final SourceType type, final ReadGrantConfig grant) {

        if (!grant.previews()) {

            return Optional.empty();
        }
        return Stream
            .of(incompletePreview(grant), overlappingPreview(grant), unknownPreviewState(type, grant),
                unknownPreviewField(metadata, grant), differingPreviewFields(metadata, grant))
            .flatMap(Optional::stream)
            .findFirst();
    }

    private static Optional<String> incompletePreview(final ReadGrantConfig grant) {

        if (grant.previewValues().isEmpty() || grant.previewFields().isEmpty() || grant.whenProperty().isEmpty()) {

            return Optional.of("declares a preview and needs all of whenProperty, previewValues and previewFields");
        }
        return Optional.empty();
    }

    private static Optional<String> overlappingPreview(final ReadGrantConfig grant) {

        if (grant.previewValues().stream().anyMatch(grant.whenValues()::contains)) {

            return Optional.of("lists a value in both whenValues and previewValues: a grant row is either "
                + "previewed or open, never both");
        }
        return Optional.empty();
    }

    private static Optional<String> unknownPreviewState(final SourceType type, final ReadGrantConfig grant) {

        final Optional<SourceType> declaration
            = property(type, grant.whenProperty()).flatMap(condition -> condition.type().declaration());

        if (declaration.isPresent()
            && !declaration.get().enumConstantNames().isEmpty()
            && !declaration.get().enumConstantNames().containsAll(grant.previewValues())) {

            return Optional
                .of("lists a previewValues entry that is not a constant of the " + grant.whenProperty() + " enum");
        }
        return Optional.empty();
    }

    private static Optional<String> unknownPreviewField(final EntityMetadata metadata, final ReadGrantConfig grant) {

        return grant.previewFields()
            .stream()
            .filter(field -> metadata.properties()
                .stream()
                .noneMatch(property -> property.fieldName().equals(field) && !property.isRelationship()))
            .map(field -> "lists the previewFields entry \""
                + field
                + "\", which is not a scalar property of "
                + metadata.entitySimpleName()
                + " (the identifier is always part of the preview, relationships "
                + "cannot be previewed)")
            .findFirst();
    }

    private static Optional<String> differingPreviewFields(final EntityMetadata metadata, final ReadGrantConfig grant) {

        final boolean same = metadata.ownership()
            .readGrants()
            .stream()
            .filter(ReadGrantConfig::previews)
            .allMatch(other -> other.previewFields().equals(grant.previewFields()));

        if (same) {

            return Optional.empty();
        }
        return Optional.of("declares other previewFields than another grant of "
            + metadata.entitySimpleName()
            + ": the generated preview has one shape per entity");
    }

    @SuppressWarnings("checkstyle:ReturnCount")
    private static boolean conditionHolds(final SourceType type, final ReadGrantConfig grant) {

        if (grant.whenProperty().isEmpty()) {

            return grant.whenValues().isEmpty();
        }
        final Optional<SourceProperty> condition = property(type, grant.whenProperty());

        if (condition.isEmpty() || grant.whenValues().isEmpty()) {

            return false;
        }
        final Optional<SourceType> declaration = condition.get().type().declaration();

        if (declaration.isEmpty() || declaration.get().enumConstantNames().isEmpty()) {

            return true;
        }
        return declaration.get().enumConstantNames().containsAll(grant.whenValues());
    }

    private static Optional<SourceProperty> property(final SourceType type, final String name) {

        return type.properties().stream().filter(candidate -> candidate.simpleName().equals(name)).findFirst();
    }

    private static String missing(final String grantEntity, final String member, final String property) {

        return PREFIX
            + grantEntity
            + ".class, "
            + member
            + " = \""
            + property
            + "\")) names no property of "
            + grantEntity;
    }

    private static Optional<Resolved> refuse(
        final String message, final SourceElement origin, final SourceEnvironment environment) {

        environment.error(message, origin);
        return Optional.empty();
    }

    /** The store the owned entity, and so its grant entities, is persisted with. */
    private enum Store {

        /** R2DBC: the grant entity is a mapped class and its target a key property. */
        R2DBC("PersistR2dbc"),

        /** JPA: the grant entity is a mapped class and its target a to-one attribute. */
        JPA("PersistJpa"),

        /** JDBC: the grant entity is a mapped class and its target a to-one aggregate reference. */
        JDBC("PersistJdbc"),

        /** jOOQ: the grant entity is a table, addressed by the names the schema gives it. */
        JOOQ("PersistJooq");

        /** The annotation naming the store. */
        private final String annotationName;

        Store(final String persistAnnotation) {

            this.annotationName = persistAnnotation;
        }

        String annotation() {

            return annotationName;
        }

        // The grant entity is stored the way the stack stores it: by its own @Persist* annotation, otherwise by the
        // build's default backend, the answer the owned entity's own store was resolved from. No annotation is
        // needed on an entity the default already covers.
        boolean persists(final SourceType type, final Map<String, String> options) {

            final AdapterPlan plan = SourceAdapterPlanReader.resolve(type, DefaultPersistence.from(options));

            return switch (this) {

                case R2DBC -> plan.hasR2dbcOutput();
                case JPA -> plan.hasJpaOutput();
                case JDBC -> plan.hasJdbcOutput();
                case JOOQ -> plan.hasJooqOutput();
            };
        }

        @SuppressWarnings("checkstyle:ReturnCount")
        static Store of(final EntityMetadata metadata) {

            if (metadata.adapterPlan().hasR2dbcOutput()) {

                return R2DBC;
            }

            if (metadata.adapterPlan().hasJooqOutput()) {

                return JOOQ;
            }

            if (metadata.adapterPlan().hasJdbcOutput()) {

                return JDBC;
            }
            return JPA;
        }

        Resolved resolved(
            final EntityMetadata metadata, final SourceType type, final ReadGrantConfig grant,
            final OwnershipConfig issuer) {

            return switch (this) {

                case R2DBC -> new Resolved(SourceEntityTypeNameResolver.resolve(type).canonicalName(),
                    R2dbcReferenceKeys.keyName(grant.targetProperty()), grant.subjectProperty(), grant.whenProperty(),
                    grant.whenValues(), persistenceName(type, issuer.ownerProperty()),
                    metadata.entityTypeName().canonicalName(), ownerOf(metadata), grant.previewValues(),
                    grant.previewFields());
                case JPA,
                    JDBC -> new Resolved(SourceEntityTypeNameResolver.resolve(type).canonicalName(),
                        grant.targetProperty(), grant.subjectProperty(), grant.whenProperty(), grant.whenValues(),
                        issuer.ownerProperty(), metadata.entityTypeName().canonicalName(),
                        metadata.ownership().ownerProperty(), grant.previewValues(), grant.previewFields());
                case JOOQ -> new Resolved(NamingConventions.toSnakeCase(type.simpleName()),
                    grant.targetProperty().toLowerCase(Locale.ROOT) + "_id",
                    NamingConventions.toSnakeCase(grant.subjectProperty()), column(grant.whenProperty()),
                    grant.whenValues(), jooqColumn(type, issuer.ownerProperty()),
                    NamingConventions.toSnakeCase(metadata.entitySimpleName()), jooqOwner(metadata),
                    grant.previewValues(), grant.previewFields().stream().map(NamingConventions::toSnakeCase).toList());
            };
        }

        private static String jooqOwner(final EntityMetadata metadata) {

            final String owner = metadata.ownership().ownerProperty();

            if (metadata.ownerIsRelationship()) {

                return owner.toLowerCase(Locale.ROOT) + "_id";
            }
            return NamingConventions.toSnakeCase(owner);
        }

        private static String jooqColumn(final SourceType type, final String property) {

            final boolean scalar
                = property(type, property).map(found -> found.type().qualifiedName().startsWith(JAVA_PACKAGE))
                    .orElse(true);

            if (scalar) {

                return NamingConventions.toSnakeCase(property);
            }
            return property.toLowerCase(Locale.ROOT) + "_id";
        }

        private static String column(final String property) {

            if (property.isEmpty()) {

                return property;
            }
            return NamingConventions.toSnakeCase(property);
        }
    }

    /**
     * A grant resolved against its entity.
     *
     * @param entityType      the fully qualified name of the grant entity's persistence type.
     * @param targetProperty  the persistence property holding the owned row's identifier.
     * @param subjectProperty the persistence property holding the subject.
     * @param whenProperty    the persistence property the grant is conditional on, empty when unconditional.
     * @param whenValues      the values of the condition property under which the grant holds.
     * @param issuerProperty  the persistence property holding the grant entity's own owner, who issued a row.
     * @param targetType      the fully qualified name of the owned entity's persistence type.
     * @param targetOwner     the persistence property holding the owned entity's owner.
     * @param previewValues   the values of the condition property under which only the preview is readable.
     * @param previewColumns  the persistence names of the owned entity's preview fields, in preview order.
     */
    @SuppressWarnings("checkstyle:RecordComponentNumber")
    record Resolved(
        String entityType, String targetProperty, String subjectProperty, String whenProperty, List<String> whenValues,
        String issuerProperty, String targetType, String targetOwner, List<String> previewValues,
        List<String> previewColumns) {}
}
