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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Per-property filter configuration for specification-based
 * filtering.
 *
 * <p>
 * Use {@link #operators()} to override the type-driven default
 * operator set with a typed enum array. Names that do not match
 * an {@link Operator} constant cannot be expressed — misspellings
 * fail at the user's compile, not at runtime.
 * </p>
 *
 * <p>
 * On a relationship component, setting {@link #traversable()} to
 * {@code true} opts the relationship into nested-property
 * filtering: the framework registers
 * {@code <relationshipName>.<member>} dotted paths into the
 * filterable-property surface by recursing into the target
 * entity's filterable members. The runtime resolves the dotted
 * paths via the JPA Criteria API ({@code Path.get(segment)} per
 * segment), so a request like {@code GET
 * /companies?employee.name.eq=John} composes the predicate
 * {@code WHERE employee.name = 'John'} on the JOIN with the
 * target entity.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Queryable(filterable = true)
 * public record Company(@Nullable UUID id, @Filter(operators = {
 *     Operator.EQ, Operator.LIKE, Operator.STARTS_WITH
 *     }) String name, @Filter(traversable = true) Department headquarters){
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    Queryable
 * @see    Operator
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Filter {

    /**
     * The filter operators allowed on this property.
     *
     * <p>
     * When empty, the framework derives a type-driven default
     * operator set from the property's Java type:
     * </p>
     * <ul>
     * <li>{@code String} → the full string family: {@code EQ},
     * {@code NEQ}, {@code LIKE}, {@code STARTS_WITH},
     * {@code ENDS_WITH}, {@code CONTAINS} (substring),
     * {@code IN}, plus the case-insensitive {@code I_*} family
     * ({@code I_EQ}, {@code I_NEQ}, {@code I_LIKE},
     * {@code I_STARTS_WITH}, {@code I_ENDS_WITH},
     * {@code I_CONTAINS}) and the negation variants
     * ({@code NOT_LIKE}, {@code NOT_STARTS_WITH},
     * {@code NOT_ENDS_WITH}, {@code NOT_CONTAINS},
     * {@code NOT_IN}, {@code NOT_I_LIKE},
     * {@code NOT_I_STARTS_WITH}, {@code NOT_I_ENDS_WITH},
     * {@code NOT_I_CONTAINS}).</li>
     * <li>Numeric / temporal types ({@code Number},
     * {@code Instant}, {@code LocalDate}, {@code LocalDateTime},
     * ...) → {@code EQ}, {@code NEQ}, {@code GT}, {@code GTE},
     * {@code LT}, {@code LTE}, {@code BETWEEN},
     * {@code NOT_BETWEEN}.</li>
     * <li>{@code Boolean} → {@code EQ}, {@code NEQ}.</li>
     * <li>{@code Enum}, {@code UUID} → {@code EQ}, {@code NEQ},
     * {@code IN}, {@code NOT_IN}.</li>
     * <li>Any nullable property → adds {@code IS_NULL},
     * {@code IS_NOT_NULL} on top of the type-driven set.</li>
     * </ul>
     *
     * <p>
     * Setting a non-empty array replaces the type-driven defaults
     * entirely.
     * </p>
     *
     * @return the operators permitted on this property.
     */
    Operator[] operators() default {};

    /**
     * Alias for the property name in the filterable surface.
     *
     * <p>
     * Reserved for future use by typed-record code generation.
     * Not honoured by the current dynamic
     * {@code ?<field>.<op>=<value>} URL contract.
     * </p>
     *
     * @return the alias, or empty for the property name.
     */
    String alias() default "";

    /**
     * Whether to recurse into the target entity of a relationship
     * and register {@code <relationshipName>.<member>} dotted
     * paths in the filterable surface. Only meaningful on a
     * relationship component (a reference to another generated
     * entity). Defaults to {@code false}.
     *
     * <p>
     * Recursion is bounded to one hop and self-references are
     * short-circuited to prevent cycles. When {@code true}, each
     * filterable member of the target entity is registered with
     * its own type-driven default operator set (or its own
     * {@code @Filter(operators = ...)} override if present);
     * relationship-typed members of the target are NOT recursed
     * further unless the target's own {@code @Filter(traversable
     * = true)} is also present (which triggers two-hop traversal
     * the same way nested annotations do).
     * </p>
     *
     * @return {@code true} to register nested-property paths.
     */
    boolean traversable() default false;

    /**
     * Whether the framework auto-registers an inverse filter path
     * on the <em>target</em> entity for this owning-side
     * relationship. Defaults to {@code true}.
     *
     * <p>
     * When the local field is a relationship to another generated
     * entity (e.g. {@code Department.company} pointing to
     * {@code Company}), the framework automatically lights up an
     * inverse filter on the target's {@code FilterRequest} record:
     * {@code GET /companies?departments.id=<id>} returns companies
     * with at least one matching department. This is implemented
     * via a JPA Criteria {@code EXISTS} subquery correlating
     * through the owning-side foreign key — the target entity's
     * JPA model does not need a {@code @OneToMany(mappedBy = ...)}
     * field.
     * </p>
     *
     * <p>
     * The inverse path name is derived from
     * {@link Relationship#mappedBy()} when set, otherwise from the
     * owner's simple name in lower case with an {@code "s"} suffix
     * ({@code Department} → {@code departments}). When the
     * auto-derived name collides with a declared field on the
     * target, the framework fails the build with an actionable
     * error pointing at both sources.
     * </p>
     *
     * <p>
     * Set to {@code false} to suppress inverse registration —
     * useful for internal join entities or audit-only ID
     * references where the inverse filter would clutter the
     * target's wire surface without any caller benefit.
     * </p>
     *
     * @return {@code false} to suppress the auto-registered
     *         inverse filter on the target entity.
     */
    boolean inverseRegister() default true;

    /**
     * Whether the auto-registered inverse filter on the target
     * entity recurses one hop into the owner's queryable members,
     * registering {@code <inverseName>.<scalar>} paths in addition
     * to the cheap {@code <inverseName>.id} path that
     * {@link #inverseRegister()} provides for free. Defaults to
     * {@code false}.
     *
     * <p>
     * Symmetric with {@link #traversable()} on the forward
     * direction. Without this opt-in, only
     * {@code <inverseName>.id} is registered (cheap — one extra
     * record component on the target's filter request, EXISTS
     * subquery via the foreign key). With it, every queryable
     * scalar leaf on the owner becomes an inverse-traversable
     * component on the target — useful when callers need to filter
     * a parent by child attributes
     * ({@code GET /companies?departments.title.eq=Engineering})
     * but expensive in surface and one correlated subquery per
     * filtered field.
     * </p>
     *
     * @return {@code true} to also register inverse scalar leaves.
     */
    boolean inverseTraversable() default false;
}
