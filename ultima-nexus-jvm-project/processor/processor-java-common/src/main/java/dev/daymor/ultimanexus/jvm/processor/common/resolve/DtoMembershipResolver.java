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

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoFieldOverride;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Computes per-field DTO membership for a single source type by
 * applying auto-default rules (driven by recognised marker
 * annotations on each property) and then overlaying any
 * {@code @DtoField} overrides the user supplied.
 *
 * <p>
 * Auto-defaults (per field semantic role):
 * </p>
 * <ul>
 * <li>The id field — {@code RESPONSE} + {@code PATCH_REQUEST} +
 * {@code SINGLE}. Excluded from {@code REQUEST} because the server
 * allocates the id.</li>
 * <li>A field annotated with a recognised version marker (for
 * example {@code @Version}) — same as id. Required on the wire so
 * the server can detect optimistic-lock failures.</li>
 * <li>A field annotated with a recognised auditing marker
 * ({@code @CreatedDate} / {@code @CreatedBy} /
 * {@code @LastModifiedDate} / {@code @LastModifiedBy}) —
 * {@code RESPONSE} + {@code SINGLE}. Server-controlled, so never on
 * a write request.</li>
 * <li>A field annotated with a recognised computed-column marker
 * ({@code @Formula}) — {@code RESPONSE} + {@code SINGLE}. Read-only
 * by definition.</li>
 * <li>A field listed in {@code entityOnlyFieldNames} (the caller
 * passes the soft-delete flag and any other framework-controlled
 * non-wire fields here) — empty set, entity-only.</li>
 * <li>A collection-valued relationship ({@code @OneToMany} /
 * {@code @ManyToMany}) — empty set, entity-only. A to-many
 * association is served through its own sub-resource, HATEOAS
 * link, and {@code ?expand=} projection, never inlined into the
 * owning resource's body: inlining it would over-fetch on every
 * read and force the lazy collection to serialize outside its
 * persistence session. To-one references ({@code @ManyToOne} /
 * {@code @OneToOne}) stay in the body — they carry a single
 * reference that serializes safely and callers expect inline.</li>
 * <li>Every other field — every concrete target ({@code REQUEST},
 * {@code RESPONSE}, {@code PATCH_REQUEST}, {@code SINGLE}).</li>
 * </ul>
 *
 * <p>
 * Marker annotations are matched by <em>simple class name</em>, not
 * fully qualified name, so the resolver remains vendor-neutral:
 * {@code jakarta.persistence.Version},
 * {@code jakarta.persistence.Id},
 * {@code org.springframework.data.annotation.Version}, and a
 * user-defined {@code @Version} all trigger the version rule. This
 * also keeps the resolver inside {@code processor-java-common}'s
 * layering contract — no forbidden vendor FQN string literals.
 * </p>
 *
 * <p>
 * Overrides supplied by {@code @DtoField}:
 * </p>
 * <ol>
 * <li>{@code readOnly = true} ⇒ targets = {@code RESPONSE} +
 * {@code SINGLE}.</li>
 * <li>{@code writeOnly = true} ⇒ targets = every concrete target
 * minus {@code RESPONSE}.</li>
 * <li>{@code only} is non-default ⇒ targets = the concrete
 * expansion of {@code only}; {@code ALL} expands to every
 * concrete target; {@code NONE} produces an empty set.</li>
 * <li>{@code exclude} is non-default ⇒ targets = auto-default minus
 * the concrete expansion of {@code exclude}.</li>
 * <li>Otherwise ⇒ targets = auto-default.</li>
 * </ol>
 *
 * <p>
 * Compile-time validation rules (reported as an error on the source
 * declaration when a {@link SourceEnvironment} is supplied):
 * </p>
 * <ul>
 * <li>{@code only} and {@code exclude} both non-default on the
 * same field.</li>
 * <li>{@code readOnly = true} and {@code writeOnly = true} on the
 * same field.</li>
 * <li>{@code only = NONE} on the id field — the entity cannot be
 * addressed without an id in responses and patches.</li>
 * <li>{@code only = REQUEST} on a {@code @Version} field — would
 * break optimistic-locking detection on responses and patches.</li>
 * <li>Any non-absent {@code @DtoField} present when the type's
 * resolved {@link DtoConfig#mode()} is {@code NONE} — no DTOs
 * are generated, so the annotation has no effect and the silence
 * would mislead.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DtoMembershipResolver {

    /**
     * Every concrete DTO target. Excludes the sentinels
     * {@link DtoTarget#ALL} (a literal that the resolver expands)
     * and {@link DtoTarget#NONE} (used only as an explicit
     * exclusion marker).
     */
    public static final Set<DtoTarget> EVERY_CONCRETE_TARGET
        = EnumSet.of(DtoTarget.REQUEST, DtoTarget.RESPONSE, DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE);

    /** Read-only auto-default: response + unified DTO only. */
    public static final Set<DtoTarget> READ_ONLY_TARGETS = EnumSet.of(DtoTarget.RESPONSE, DtoTarget.SINGLE);

    /** Id / version auto-default: response + patch + unified DTO. */
    public static final Set<DtoTarget> SERVER_ALLOCATED_TARGETS
        = EnumSet.of(DtoTarget.RESPONSE, DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE);

    /**
     * Client-supplied-id auto-default: every concrete target including
     * {@code REQUEST}. A strongly-typed {@code @EmbeddedId} cannot be
     * server-allocated, so the create request must carry it.
     */
    public static final Set<DtoTarget> CLIENT_SUPPLIED_ID_TARGETS = EVERY_CONCRETE_TARGET;

    /** Marker annotation simple names that trigger the version auto-default. */
    private static final Set<String> VERSION_MARKERS = Set.of("Version");

    /** Marker annotation simple names that trigger the auditing auto-default (RESPONSE-only). */
    private static final Set<String> AUDIT_MARKERS
        = Set.of("CreatedDate", "CreatedBy", "LastModifiedDate", "LastModifiedBy");

    /** Marker annotation simple names that trigger the formula auto-default (RESPONSE-only). */
    private static final Set<String> FORMULA_MARKERS = Set.of("Formula");

    /** Reused prefix for {@code @DtoField} compile-error messages. */
    private static final String DTO_FIELD_PREFIX = "@DtoField on '";

    private DtoMembershipResolver() {

        // Not instantiable
    }

    /**
     * Resolves per-field membership, with the id allocation strategy
     * deciding whether the id appears in the create request.
     *
     * @param  properties           the property descriptors of the
     *                              source type, in source order
     * @param  idFieldName          the source-field name of the id
     *                              property
     * @param  entityOnlyFieldNames fields the framework excludes from
     *                              every DTO regardless of annotation
     * @param  fieldOverrides       per-field {@code @DtoField} overrides
     * @param  dtoConfig            the resolved {@code @GenerateDto}
     *                              configuration
     * @param  idAllocation         whether the id is server-allocated
     *                              (excluded from the request) or
     *                              client-supplied (included)
     * @param  reporting            the compile-time error-reporting
     *                              context
     * @return                      the resolved membership; field keys
     *                              preserve source order
     */
    public static DtoMembership resolve(
        final List<PropertyDescriptor> properties, final String idFieldName, final Set<String> entityOnlyFieldNames,
        final Map<String, DtoFieldOverride> fieldOverrides, final DtoConfig dtoConfig, final IdAllocation idAllocation,
        final Reporting reporting) {

        final Map<String, Set<DtoTarget>> byField = new LinkedHashMap<>(properties.size());

        for (final PropertyDescriptor property: properties) {

            final String fieldName = property.fieldName();
            final DtoFieldOverride override = fieldOverrides.getOrDefault(fieldName, DtoFieldOverride.ABSENT);
            final Set<DtoTarget> autoDefault
                = autoDefaultFor(property, fieldName, idFieldName, entityOnlyFieldNames, idAllocation);

            validateOverride(fieldName, override, idFieldName, isVersionField(property), dtoConfig, reporting);

            byField.put(fieldName, applyOverride(autoDefault, override));
        }
        return new DtoMembership(byField);
    }

    /**
     * Resolves membership for the given properties and returns the
     * insertion-ordered set of field names that appear in the given
     * DTO target.
     *
     * <p>
     * Convenience for callers that need only the membership of one
     * target (for example the {@code PATCH_REQUEST} field set used to
     * narrow a generated patch applier). The returned set preserves
     * source declaration order.
     * </p>
     *
     * @param  properties           the source properties, in source
     *                              order
     * @param  idFieldName          the source-field name of the id
     *                              property
     * @param  entityOnlyFieldNames fields the framework excludes from
     *                              every DTO regardless of annotation
     * @param  fieldOverrides       per-field {@code @DtoField}
     *                              overrides
     * @param  dtoConfig            the resolved {@code @GenerateDto}
     *                              configuration
     * @param  target               the DTO target to project onto
     * @return                      the ordered field names present in
     *                              {@code target}
     */
    public static Set<String> membersIn(
        final List<PropertyDescriptor> properties, final String idFieldName, final Set<String> entityOnlyFieldNames,
        final Map<String, DtoFieldOverride> fieldOverrides, final DtoConfig dtoConfig, final DtoTarget target) {

        final DtoMembership membership = resolve(properties, idFieldName, entityOnlyFieldNames, fieldOverrides,
            dtoConfig, IdAllocation.SERVER_ALLOCATED, Reporting.none());
        final Set<String> members = new LinkedHashSet<>();

        for (final PropertyDescriptor property: properties) {

            if (membership.includesIn(property.fieldName(), target)) {

                members.add(property.fieldName());
            }
        }
        return Collections.unmodifiableSet(members);
    }

    /**
     * Returns whether a property carries a marker by which the server fills
     * it in — a version, an audit column or a formula — so no request
     * carries it.
     *
     * {@snippet :
     *
     * boolean serverManaged = DtoMembershipResolver.isServerManaged(createdAt); // @CreatedDate -> true
     * }
     *
     * @param  property the property to inspect
     * @return          {@code true} when the server fills the property in
     */
    public static boolean isServerManaged(final PropertyDescriptor property) {

        return isVersionField(property)
            || hasAnyMarker(property, AUDIT_MARKERS)
            || hasAnyMarker(property, FORMULA_MARKERS);
    }

    private static Set<DtoTarget> autoDefaultFor(
        final PropertyDescriptor property, final String fieldName, final String idFieldName,
        final Set<String> entityOnlyFieldNames, final IdAllocation idAllocation) {

        final Set<DtoTarget> result;

        if (entityOnlyFieldNames.contains(fieldName) || isCollectionRelationship(property)) {

            result = Set.of();
        } else if (fieldName.equals(idFieldName) && idAllocation == IdAllocation.CLIENT_SUPPLIED) {

            result = CLIENT_SUPPLIED_ID_TARGETS;
        } else if (fieldName.equals(idFieldName) || isVersionField(property)) {

            result = SERVER_ALLOCATED_TARGETS;
        } else if (hasAnyMarker(property, AUDIT_MARKERS) || hasAnyMarker(property, FORMULA_MARKERS)) {

            result = READ_ONLY_TARGETS;
        } else {

            result = EVERY_CONCRETE_TARGET;
        }
        return result;
    }

    private static Set<DtoTarget> applyOverride(final Set<DtoTarget> autoDefault, final DtoFieldOverride override) {

        final Set<DtoTarget> result;

        if (override.isAbsent()) {

            result = autoDefault;
        } else if (override.readOnly()) {

            result = READ_ONLY_TARGETS;
        } else if (override.writeOnly()) {

            final Set<DtoTarget> targets = EnumSet.copyOf(EVERY_CONCRETE_TARGET);
            targets.remove(DtoTarget.RESPONSE);
            result = targets;
        } else if (override.hasOnly()) {

            result = expandTargets(override.only());
        } else if (override.hasExclude()) {

            result = subtractFromAutoDefault(autoDefault, override.exclude());
        } else {

            result = autoDefault;
        }
        return result;
    }

    private static Set<DtoTarget> subtractFromAutoDefault(final Set<DtoTarget> autoDefault, final Set<DtoTarget> raw) {

        final Set<DtoTarget> targets;

        if (autoDefault.isEmpty()) {

            targets = EnumSet.noneOf(DtoTarget.class);
        } else {

            targets = EnumSet.copyOf(autoDefault);
        }
        targets.removeAll(expandTargets(raw));
        return targets;
    }

    private static Set<DtoTarget> expandTargets(final Set<DtoTarget> raw) {

        if (raw.contains(DtoTarget.NONE)) {

            return Set.of();
        }

        if (raw.contains(DtoTarget.ALL)) {

            return EnumSet.copyOf(EVERY_CONCRETE_TARGET);
        }
        final Set<DtoTarget> targets = EnumSet.noneOf(DtoTarget.class);
        targets.addAll(raw);
        targets.remove(DtoTarget.ALL);
        targets.remove(DtoTarget.NONE);
        return targets;
    }

    private static boolean isVersionField(final PropertyDescriptor property) {

        return hasAnyMarker(property, VERSION_MARKERS);
    }

    private static boolean isCollectionRelationship(final PropertyDescriptor property) {

        final RelationshipDescriptor relationship = property.relationship();
        return relationship != null && relationship.isCollection();
    }

    private static boolean hasAnyMarker(final PropertyDescriptor property, final Set<String> markerSimpleNames) {

        for (final AnnotationSpec spec: property.annotations()) {

            if (spec.type instanceof final ClassName className && markerSimpleNames.contains(className.simpleName())) {

                return true;
            }
        }
        return false;
    }

    private static void validateOverride(
        final String fieldName, final DtoFieldOverride override, final String idFieldName, final boolean isVersionField,
        final DtoConfig dtoConfig, final Reporting reporting) {

        if (override.isAbsent()) {

            return;
        }

        if (failsModeNoneCheck(fieldName, dtoConfig, reporting)) {

            return;
        }
        checkOnlyAndExcludeConflict(fieldName, override, reporting);
        checkReadOnlyAndWriteOnlyConflict(fieldName, override, reporting);
        checkIdFieldNotOnlyNone(fieldName, idFieldName, override, reporting);
        checkVersionFieldNotOnlyRequest(fieldName, isVersionField, override, reporting);
    }

    private static
        boolean failsModeNoneCheck(final String fieldName, final DtoConfig dtoConfig, final Reporting reporting) {

        if (dtoConfig.mode() != DtoConfig.Mode.NONE) {

            return false;
        }
        reporting.report(
            DTO_FIELD_PREFIX + fieldName + "' has no effect because @GenerateDto(mode = NONE) generates no DTOs");
        return true;
    }

    private static void checkOnlyAndExcludeConflict(
        final String fieldName, final DtoFieldOverride override, final Reporting reporting) {

        if (override.hasOnly() && override.hasExclude()) {

            reporting.report(DTO_FIELD_PREFIX + fieldName + "' cannot set both 'only' and 'exclude' — pick one");
        }
    }

    private static void checkReadOnlyAndWriteOnlyConflict(
        final String fieldName, final DtoFieldOverride override, final Reporting reporting) {

        if (override.readOnly() && override.writeOnly()) {

            reporting
                .report(DTO_FIELD_PREFIX + fieldName + "' cannot set both 'readOnly = true' and 'writeOnly = true'");
        }
    }

    private static void checkIdFieldNotOnlyNone(
        final String fieldName, final String idFieldName, final DtoFieldOverride override, final Reporting reporting) {

        if (fieldName.equals(idFieldName) && override.hasOnly() && override.only().contains(DtoTarget.NONE)) {

            reporting.report("@DtoField(only = NONE) on the id field '"
                + fieldName
                + "' is not allowed — the entity cannot be addressed without an id");
        }
    }

    private static void checkVersionFieldNotOnlyRequest(
        final String fieldName, final boolean isVersionField, final DtoFieldOverride override,
        final Reporting reporting) {

        if (!isVersionField
            || !override.hasOnly()
            || override.only().size() != 1
            || !override.only().contains(DtoTarget.REQUEST)) {

            return;
        }
        reporting.report("@DtoField(only = REQUEST) on the @Version field '"
            + fieldName
            + "' is not allowed — optimistic-locking detection requires the version on responses and patches");
    }

    /**
     * How the entity's identifier is allocated, which decides whether
     * the id appears in the create request DTO.
     */
    public enum IdAllocation {

        /**
         * The server allocates the id (e.g. {@code @GeneratedValue}); it
         * is excluded from the create request.
         */
        SERVER_ALLOCATED,

        /**
         * The client supplies the id (a strongly-typed
         * {@code @EmbeddedId} cannot be server-generated); it is included
         * in the create request.
         */
        CLIENT_SUPPLIED
    }

    /**
     * The compile-time error-reporting context for membership resolution.
     *
     * <p>
     * Both parts travel together — an error is reported against a declaration
     * through an environment, so neither is useful alone. A caller that
     * resolves membership without wanting diagnostics passes {@link #none()}
     * instead of a half-populated context. Neither part is exposed: the
     * context reports on its own behalf so a caller cannot reach the
     * environment through it.
     * </p>
     */
    public static final class Reporting {

        /** The declaration errors are reported against, or {@code null} to report nothing. */
        private final @Nullable SourceElement sourceElement;

        /** The environment errors are reported through, or {@code null} to report nothing. */
        private final @Nullable SourceEnvironment environment;

        /**
         * Creates a context that reports errors against a declaration.
         *
         * @param sourceElement the declaration errors are reported against
         * @param environment   the environment errors are reported through
         */
        public Reporting(final SourceElement sourceElement, final SourceEnvironment environment) {

            this.sourceElement = sourceElement;
            this.environment = environment;
        }

        private Reporting() {

            sourceElement = null;
            environment = null;
        }

        /**
         * Returns a context that reports nothing, for a caller resolving
         * membership only to read the result.
         *
         * @return the silent reporting context
         */
        public static Reporting none() {

            return new Reporting();
        }

        /**
         * Reports an error when this context carries somewhere to report it.
         *
         * @param message the diagnostic text
         */
        void report(final String message) {

            if (environment == null || sourceElement == null) {

                return;
            }
            environment.error(message, sourceElement);
        }
    }
}
