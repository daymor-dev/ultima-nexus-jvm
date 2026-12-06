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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * An ordered list of {@link Sort} directives, from highest
 * precedence to lowest.
 *
 * <p>
 * Multi-field ordering is expressed by composing several
 * {@link Sort} directives: the first sort is the primary ordering,
 * the second is the tiebreaker, and so on.
 * </p>
 *
 * {@snippet :
 *
 * Order<Company> byNameThenDate = Order.by(Sort.asc("name"), Sort.desc("createdAt"));
 *
 * Order<Company> unsorted = Order.unsorted();
 * }
 *
 * @param  sorts The sort directives, ordered by precedence. Must
 *               not be {@code null}. The list is defensively copied
 *               so the record is deeply immutable.
 * @param  <T>   The entity type being ordered. Used only for
 *               type-safety in repository method signatures.
 * @author       Malcolm Rozé
 * @see          Sort
 * @since        0.9.0
 */
public record Order<T>(List<Sort<? super T>> sorts) implements Iterable<Sort<? super T>> {

    /**
     * Canonical constructor defensively copying the list and
     * rejecting {@code null} elements.
     */
    public Order {

        Objects.requireNonNull(sorts, "sorts");
        sorts = List.copyOf(sorts);
    }

    /**
     * Creates an order from the given sort directives, in the
     * given precedence.
     *
     * @param  sorts The sort directives.
     * @param  <T>   The entity type being ordered.
     * @return       A new {@code Order} with the given precedence.
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> Order<T> by(final Sort<? super T>... sorts) {

        final List<Sort<? super T>> copy = Arrays.asList(sorts);
        return new Order<>(copy);
    }

    /**
     * Creates an order from the given list of sort directives.
     *
     * @param  sorts The sort directives, ordered by precedence.
     * @param  <T>   The entity type being ordered.
     * @return       A new {@code Order} with the given precedence.
     */
    public static <T> Order<T> by(final List<Sort<? super T>> sorts) {

        return new Order<>(sorts);
    }

    /**
     * Returns the empty order, meaning "no ordering specified".
     *
     * @param  <T> The entity type being ordered.
     * @return     An empty {@code Order}.
     */
    public static <T> Order<T> unsorted() {

        return new Order<>(List.of());
    }

    /**
     * Returns {@code true} if this order has no directives.
     *
     * @return {@code true} if {@link #sorts()} is empty.
     */
    public boolean isUnsorted() {

        return sorts.isEmpty();
    }

    /**
     * Returns {@code true} if this order has at least one
     * directive.
     *
     * @return {@code true} if {@link #sorts()} is non-empty.
     */
    public boolean isSorted() {

        return !sorts.isEmpty();
    }

    @Override
    public Iterator<Sort<? super T>> iterator() {

        return sorts.iterator();
    }

    /**
     * Reinterprets this order against a different target type.
     *
     * <p>
     * The type parameter is phantom — a {@link Sort} carries only a
     * property name and a direction, never a value of the target
     * type — so reinterpreting the ordering target is a pure
     * compile-time relabelling with no runtime effect. A
     * persistence adapter that holds an {@code Order} bound to the
     * application-layer domain type but must hand it to a repository
     * method bound to the JPA entity type uses this to bridge the
     * two without rebuilding the directive list.
     * </p>
     *
     * {@snippet :
     *
     * Order<Company> domainOrder = Order.by(Sort.asc("name"));
     *
     * Order<CompanyEntity> entityOrder = domainOrder.cast();
     * }
     *
     * @param  <R> the reinterpreted ordering target type.
     * @return     this order viewed as an {@code Order<R>}.
     */
    @SuppressWarnings("unchecked")
    public <R> Order<R> cast() {

        return (Order<R>) this;
    }
}
