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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * Specification for one mapping-direction triple between the
 * mapper's primary type (the Domain) and a counterpart type (a
 * DTO record, a JPA entity, etc.).
 *
 * <p>
 * Each generated mapper interface holds one Domain type and a list
 * of {@code MapperMethodSpec} bindings, one per counterpart type.
 * In SINGLE mode the list has one spec (Domain↔Dto). In SPLIT mode
 * the DTO-side mapper holds two or three specs (Domain↔Response,
 * Domain↔Request, optional Domain↔PatchRequest). The Domain↔Entity
 * mapper always has one spec.
 * </p>
 *
 * <p>
 * The {@code forwardName} carries the Domain → counterpart
 * direction. When the counterpart is input-only (e.g. a Request DTO
 * that is never produced from a Domain), pass an empty string to
 * skip the forward method — only the reverse direction is then
 * emitted.
 * </p>
 *
 * <p>
 * The {@code updateName}, when non-{@code null}, asks for an
 * additional {@code void <updateName>(Domain source, @MappingTarget
 * counterpart target)} method — an in-place merge that writes the
 * Domain's mutable scalars onto an existing (managed) counterpart
 * instance. The framework uses this for SINGLE-mode updates so the
 * persistence adapter can fetch the managed entity, merge the
 * domain onto it, and let Hibernate dirty-checking / {@code @Version}
 * / audit columns behave as for a hand-written update. Pass
 * {@code null} to skip emission.
 * </p>
 *
 * <p>
 * {@code ignoredReverseTargets} names the Domain properties the
 * counterpart omits, so the reverse {@code <reverseName>} method
 * carries an {@code @Mapping(target = "<name>", ignore = true)} for
 * each — required because a Request DTO drops server-owned fields
 * (the id, read-only members) that the Domain still declares, and
 * MapStruct otherwise fails on the unmapped target. Empty for a
 * counterpart whose shape covers every Domain property (e.g. the
 * Response DTO).
 * </p>
 *
 * @param  otherType             the counterpart type bound to the
 *                               Domain
 * @param  forwardName           the Domain → counterpart method
 *                               name; pass the empty string to skip
 *                               emission
 * @param  reverseName           the counterpart → Domain method
 *                               name; always emitted
 * @param  updateName            the optional in-place update method
 *                               name, or {@code null} to skip
 *                               emission
 * @param  ignoredReverseTargets the Domain property names to ignore
 *                               on the reverse method
 * @param  ignoredUpdateTargets  the counterpart property names to
 *                               ignore on every direction that
 *                               <em>targets</em> the counterpart —
 *                               both the forward {@code <forwardName>}
 *                               (Domain → counterpart) and the
 *                               in-place {@code <updateName>} merge.
 *                               For the Domain↔Entity mapper these
 *                               are the framework-managed columns
 *                               (id, version, audit, formula,
 *                               relationships) that the domain never
 *                               supplies and Hibernate / auditing
 *                               populate. Empty for DTO mappers.
 * @param  disableReverseBuilder when {@code true}, the reverse
 *                               ({@code <reverseName>}) method disables
 *                               MapStruct builder detection so an immutable
 *                               record target is built through its
 *                               canonical constructor — used by the
 *                               business-action bridge whose source record
 *                               carries action methods MapStruct would
 *                               otherwise mistake for fluent setters.
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record MapperMethodSpec(
    TypeName otherType, String forwardName, String reverseName, @Nullable String updateName,
    Set<String> ignoredReverseTargets, Set<String> ignoredUpdateTargets, boolean disableReverseBuilder) {

    /**
     * Canonical constructor defensively copying the ignored-target
     * sets so the record stays immutable.
     */
    public MapperMethodSpec {

        ignoredReverseTargets = Set.copyOf(ignoredReverseTargets);
        ignoredUpdateTargets = Set.copyOf(ignoredUpdateTargets);
    }

    /**
     * Convenience factory for a spec with no in-place update method
     * and no ignored reverse targets.
     *
     * @param  otherType   the counterpart type bound to the Domain
     * @param  forwardName the Domain → counterpart method name;
     *                     pass the empty string to skip emission
     * @param  reverseName the counterpart → Domain method name
     * @return             a spec with {@code updateName == null} and
     *                     no ignored reverse targets
     */
    public static MapperMethodSpec of(final TypeName otherType, final String forwardName, final String reverseName) {

        return new MapperMethodSpec(otherType, forwardName, reverseName, null, Set.of(), Set.of(), false);
    }

    /**
     * Convenience factory for a bidirectional spec whose counterpart
     * omits the given Domain properties, so the reverse
     * (counterpart → Domain) method ignores them.
     *
     * <p>
     * Used by the unified ({@code SINGLE}) DTO, which round-trips both
     * directions yet omits collection-valued relationships from its wire
     * shape: the reverse mapping must ignore those Domain properties so
     * MapStruct does not report them as unmapped targets.
     * </p>
     *
     * @param  otherType      the counterpart type bound to the Domain
     * @param  forwardName    the Domain → counterpart method name
     * @param  reverseName    the counterpart → Domain method name
     * @param  ignoredTargets the Domain property names to ignore on the
     *                        reverse method
     * @return                a bidirectional spec carrying the ignored
     *                        reverse targets
     */
    public static MapperMethodSpec ofWithIgnoredReverse(
        final TypeName otherType, final String forwardName, final String reverseName,
        final List<String> ignoredTargets) {

        return new MapperMethodSpec(otherType, forwardName, reverseName, null, Set.copyOf(ignoredTargets), Set.of(),
            false);
    }

    /**
     * Convenience factory for a reverse-only ({@code forwardName}
     * empty) spec whose counterpart omits the given Domain
     * properties.
     *
     * @param  otherType      the counterpart type bound to the
     *                        Domain
     * @param  reverseName    the counterpart → Domain method name
     * @param  ignoredTargets the Domain property names to ignore on
     *                        the reverse method
     * @return                a reverse-only spec carrying the
     *                        ignored targets
     */
    public static MapperMethodSpec reverseOnly(
        final TypeName otherType, final String reverseName, final List<String> ignoredTargets) {

        return new MapperMethodSpec(otherType, "", reverseName, null, Set.copyOf(ignoredTargets), Set.of(), false);
    }

    /**
     * Convenience factory for the Domain↔Entity spec that also
     * emits an in-place update method, ignoring the
     * framework-managed counterpart columns on that update.
     *
     * @param  otherType            the counterpart (entity) type
     * @param  forwardName          the Domain → entity method name
     * @param  reverseName          the entity → Domain method name
     * @param  updateName           the in-place update method name
     * @param  ignoredUpdateTargets the entity property names to
     *                              ignore on the update method
     * @return                      a spec carrying the update method
     */
    public static MapperMethodSpec withUpdate(
        final TypeName otherType, final String forwardName, final String reverseName, final String updateName,
        final Set<String> ignoredUpdateTargets) {

        return withUpdate(otherType, forwardName, reverseName, updateName, ignoredUpdateTargets, Set.of());
    }

    /**
     * Convenience factory for a spec with an in-place merge method whose
     * reverse direction also omits members.
     *
     * <p>
     * The entity mapper needs this: a relationship it must not write on the
     * way in must equally not be read on the way out, since reading it
     * touches a lazily-loaded association after the persistence session has
     * closed.
     * </p>
     *
     * {@snippet :
     *
     * MapperMethodSpec spec = MapperMethodSpec.withUpdate(entityType, "toEntity", "toDomain", "patchEntity",
     *     managedColumns, managedColumns);
     * }
     *
     * @param  otherType             the counterpart type bound to the Domain
     * @param  forwardName           the Domain → counterpart method name
     * @param  reverseName           the counterpart → Domain method name
     * @param  updateName            the in-place merge method name
     * @param  ignoredUpdateTargets  the counterpart member names to ignore on
     *                               the forward and merge methods
     * @param  ignoredReverseTargets the Domain member names to ignore on the
     *                               reverse method
     * @return                       the spec carrying both ignore sets
     */
    public static MapperMethodSpec withUpdate(
        final TypeName otherType, final String forwardName, final String reverseName, final String updateName,
        final Set<String> ignoredUpdateTargets, final Set<String> ignoredReverseTargets) {

        return new MapperMethodSpec(otherType, forwardName, reverseName, updateName, Set.copyOf(ignoredReverseTargets),
            Set.copyOf(ignoredUpdateTargets), false);
    }

    /**
     * Convenience factory for the business-action bridge spec: like
     * {@link #withUpdate} but disabling builder detection on the reverse
     * (counterpart → Domain) method, so MapStruct constructs the immutable
     * source record through its canonical constructor and does not mistake
     * the record's action methods for fluent builder setters.
     *
     * <p>
     * No in-place merge method is emitted: the framework's domain types are
     * immutable, so a self-mutation's result is merged onto the loaded
     * entity through its builder in the generated use case rather than by a
     * MapStruct {@code @MappingTarget} method (which cannot write a
     * setterless target).
     * </p>
     *
     * @param  otherType             the counterpart (domain) type the
     *                               action loads and persists
     * @param  forwardName           the source → domain method name
     * @param  reverseName           the domain → source method name
     * @param  ignoredReverseTargets the source-record member names to ignore
     *                               on the reverse method — the action
     *                               methods themselves, which MapStruct
     *                               would otherwise treat as fluent setters
     *                               on the record target
     * @param  ignoredUpdateTargets  the domain property names to ignore on
     *                               the forward method
     * @return                       a spec with reverse builder detection
     *                               disabled
     */
    public static MapperMethodSpec withActionBridge(
        final TypeName otherType, final String forwardName, final String reverseName,
        final Set<String> ignoredReverseTargets, final Set<String> ignoredUpdateTargets) {

        return new MapperMethodSpec(otherType, forwardName, reverseName, null, Set.copyOf(ignoredReverseTargets),
            Set.copyOf(ignoredUpdateTargets), true);
    }
}
