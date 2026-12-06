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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reads who a changed row belongs to from the entity snapshot a committed
 * event carries, by the entity's declared {@link OwnershipPolicy}.
 *
 * <p>
 * The policy names the owner property path and, optionally, the boolean
 * property publishing the row. An owner that is a related entity rather
 * than a scalar is reduced to its identifier, the value the generated
 * queries compare. A row owned through a parent is read through the
 * parent. Anything unreadable (a missing accessor, a parent the snapshot
 * does not carry) yields {@link ChangeAudience#unresolved()}, which no
 * scoped subscriber receives.
 * </p>
 *
 * {@snippet :
 *
 * ChangeAudience audience = ChangeAudiences.of(policy, entitySnapshot);
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeAudience
 * @see    OwnershipPolicy
 * @since  0.9.0
 */
final class ChangeAudiences {

    /** Marks a property no accessor reads, as distinct from one that reads {@code null}. */
    private static final Object MISSING = new Object();

    private ChangeAudiences() {

        // Not instantiable
    }

    /**
     * Resolves the audience of a changed row.
     *
     * @param  policy the entity's ownership declaration.
     * @param  entity the committed entity snapshot.
     * @return        the audience, never {@code null}.
     */
    static ChangeAudience of(final OwnershipPolicy policy, final Object entity) {

        Objects.requireNonNull(policy, "policy");
        Objects.requireNonNull(entity, "entity");
        final Object root = rootOf(policy, entity);

        if (root == null || root == MISSING) {

            return ChangeAudience.unresolved();
        }
        final Object owner = walk(root, policy.ownerPath());

        if (owner == MISSING) {

            return ChangeAudience.unresolved();
        }

        return attribute(owner, published(policy, root)).withNamedSubjects(party(policy, root), idOf(root));
    }

    // The row's second subject, compared as text with the subscriber's like the owner is.
    @Nullable
    private static String party(final OwnershipPolicy policy, final Object root) {

        if (!policy.hasParty()) {

            return null;
        }
        final Object party = read(root, policy.partyAttribute());

        if (party == null || party == MISSING) {

            return null;
        }
        return idOf(party);
    }

    // The identifier a read grant opens: the row's own, or its parent's for a row owned through one.
    @Nullable
    private static String idOf(final Object root) {

        final Object id = identityOf(root);

        if (id == null || id == MISSING) {

            return null;
        }
        return String.valueOf(id);
    }

    // A row owned through a parent is read through the parent; a directly owned row is its own root.
    @Nullable
    private static Object rootOf(final OwnershipPolicy policy, final Object entity) {

        if (policy.derived()) {

            return read(entity, policy.through());
        }
        return entity;
    }

    @Nullable
    private static Object walk(final Object root, final String path) {

        Object current = root;

        for (final String segment: path.split("\\.")) {

            if (current == null || current == MISSING) {

                break;
            }
            current = read(current, segment);
        }
        return current;
    }

    private static ChangeAudience attribute(final @Nullable Object owner, final boolean published) {

        if (owner == null) {

            return new ChangeAudience(null, published, true);
        }
        final Object identity = identityOf(owner);

        if (identity == null || identity == MISSING) {

            return ChangeAudience.unresolved();
        }

        return ChangeAudience.owned(String.valueOf(identity), published);
    }

    private static boolean published(final OwnershipPolicy policy, final Object root) {

        return policy.publishable() && Boolean.TRUE.equals(read(root, policy.publishedProperty()));
    }

    // A scalar owner is its own identity; a related entity is compared by its identifier.
    @Nullable
    private static Object identityOf(final Object owner) {

        if (owner instanceof CharSequence
            || owner instanceof Number
            || owner instanceof java.util.UUID
            || owner instanceof Enum<?>) {

            return owner;
        }

        if (owner instanceof final Identifiable<?> identifiable) {

            return identifiable.getId();
        }
        return read(owner, "id");
    }

    @Nullable
    private static Object read(final Object target, final String property) {

        final String capitalized = property.substring(0, 1).toUpperCase(Locale.ROOT) + property.substring(1);

        for (final String name: new String[] {
            property, "get" + capitalized, "is" + capitalized
        }) {

            final Object value = invoke(target, name);

            if (value != MISSING) {

                return value;
            }
        }
        return MISSING;
    }

    @Nullable
    private static Object invoke(final Object target, final String name) {

        try {

            final Method accessor = target.getClass().getMethod(name);
            accessor.trySetAccessible();
            return accessor.invoke(target);
        } catch (final ReflectiveOperationException ignored) {

            return MISSING;
        }
    }
}
