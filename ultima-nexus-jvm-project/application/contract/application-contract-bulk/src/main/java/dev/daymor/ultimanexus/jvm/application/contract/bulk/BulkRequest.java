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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;

/**
 * The parsed body of a body-driven bulk request: a list of items
 * plus optional per-request overrides.
 *
 * <p>
 * {@link #items()} is the payload the server iterates. For a
 * delete-by-IDs operation the items are the identifier values;
 * for create / replace / partial-update they are the input DTOs.
 * {@link #clientIds()}, when present, is parallel-indexed with
 * {@link #items()} — the entry at index {@code i} is the
 * client-supplied stable identifier for {@code items().get(i)},
 * used both to deduplicate idempotent creates inside an
 * {@code ISOLATED} batch and to let the client correlate the
 * matching {@link BulkItemOutcome} by token rather than position.
 * It may be {@code null} (no per-item identifiers) or, when
 * non-null, must be the same size as {@link #items()}.
 * </p>
 *
 * <p>
 * {@link #strategyOverride()} lets a single request choose a
 * transaction strategy other than the entity's configured
 * default; {@code null} means "use the configured default".
 * {@link #strictHandling()} mirrors the {@code Prefer:
 * handling=strict} request directive — {@code Boolean.TRUE}
 * rejects the whole request when any item is malformed,
 * {@code Boolean.FALSE} processes the valid items and skips the
 * malformed ones, and {@code null} defers to the application
 * default ({@code lenient}). Validation-handling is an axis
 * orthogonal to the transaction strategy: a request can be
 * {@code PARTIAL} + {@code strict} (validate everything up front,
 * then per-item transactions) or {@code ALL_OR_NOTHING} +
 * {@code lenient} (skip malformed items, run the rest in one
 * transaction).
 * </p>
 *
 * <p>
 * The records carried as {@code items} are treated as deeply
 * immutable by the framework; the list itself is defensively
 * copied via {@link java.util.List#copyOf(java.util.Collection)}, so neither {@code items}
 * nor {@code clientIds} may contain {@code null} elements (a
 * {@code null} item or client identifier is a client error caught
 * when the request body is parsed).
 * </p>
 *
 * <p>
 * This record carries no bean-validation constraints: it is a
 * transport-neutral value the messaging, CLI, and reactive paths
 * share, and a validation engine is a web-layer concern. Cascading
 * validation into {@link #items()} is declared where validation is
 * actually triggered — on the request-body parameter of the
 * generated controller — so an application without a validator on
 * the classpath still uses this type unchanged.
 * </p>
 *
 * {@snippet :
 *
 * BulkRequest<CompanyInput> create = BulkRequest.of(List.of(inputA, inputB));
 *
 * BulkRequest<CompanyInput> atomic = BulkRequest.of(List.of(inputA, inputB), BulkStrategy.ALL_OR_NOTHING);
 *
 * BulkRequest<CompanyInput> idempotent
 *     = new BulkRequest<>(List.of(inputA, inputB), List.of("ref-a", "ref-b"), BulkStrategy.PARTIAL, true);
 * }
 *
 * @param  <T>              the item type — an input DTO for
 *                          create/replace/patch, or an identifier
 *                          value for delete-by-IDs.
 * @param  items            the payload items in submission order;
 *                          defensively copied; never {@code null},
 *                          may be empty.
 * @param  clientIds        per-item stable identifiers,
 *                          parallel-indexed with {@code items}, or
 *                          {@code null}; when non-null, must have
 *                          the same size as {@code items}.
 * @param  strategyOverride the per-request transaction strategy,
 *                          or {@code null} to use the entity's
 *                          configured default.
 * @param  strictHandling   {@code Boolean.TRUE} for {@code Prefer:
 *                         handling=strict}, {@code Boolean.FALSE}
 *                          for {@code lenient}, {@code null} to use
 *                          the application default.
 * @author                  Malcolm Rozé
 * @see                     BulkResult
 * @see                     BulkStrategy
 * @since                   0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "Record components are defensively copied via List.copyOf in the canonical constructor, so the "
        + "generated accessors return JDK-immutable lists; SpotBugs cannot prove this through the @Nullable component")
public record BulkRequest<T>(
    List<T> items, @Nullable List<String> clientIds, @Nullable BulkStrategy strategyOverride,
    @Nullable Boolean strictHandling) {

    /**
     * Canonical constructor defensively copying {@code items} and
     * {@code clientIds} and validating that the two lists, when
     * both present, have the same size.
     *
     * @throws NullPointerException     when {@code items} is
     *                                  {@code null}, or when
     *                                  {@code items} /
     *                                  {@code clientIds} contains
     *                                  a {@code null} element.
     * @throws IllegalArgumentException when {@code clientIds} is
     *                                  non-null and its size
     *                                  differs from
     *                                  {@code items}.
     */
    public BulkRequest {

        Objects.requireNonNull(items, "items");
        items = List.copyOf(items);

        if (clientIds != null) {

            if (clientIds.size() != items.size()) {

                throw new IllegalArgumentException(
                    "clientIds, when present, must have the same size as items (clientIds="
                        + clientIds.size()
                        + ", items="
                        + items.size()
                        + ")");
            }
            clientIds = List.copyOf(clientIds);
        }
    }

    /**
     * Creates a request carrying only items — no per-item
     * identifiers, no strategy override, default validation
     * handling.
     *
     * @param  <T>   the item type.
     * @param  items the payload items.
     * @return       a new {@code BulkRequest}.
     */
    public static <T> BulkRequest<T> of(final List<T> items) {

        return new BulkRequest<>(items, null, null, null);
    }

    /**
     * Creates a request carrying items plus a transaction-strategy
     * override (no per-item identifiers, default validation
     * handling).
     *
     * @param  <T>              the item type.
     * @param  items            the payload items.
     * @param  strategyOverride the per-request transaction
     *                          strategy, or {@code null} to use
     *                          the configured default.
     * @return                  a new {@code BulkRequest}.
     */
    public static <T> BulkRequest<T> of(final List<T> items, @Nullable final BulkStrategy strategyOverride) {

        return new BulkRequest<>(items, null, strategyOverride, null);
    }

    /**
     * Returns the client-supplied identifier for the item at the
     * given index, or {@code null} when no {@code clientIds} list
     * was supplied.
     *
     * @param  index                     the zero-based item
     *                                   index.
     * @return                           the per-item client
     *                                   identifier, or
     *                                   {@code null}.
     * @throws IndexOutOfBoundsException when {@code index} is out
     *                                   of range for
     *                                   {@link #items()}.
     */
    @Nullable
    public String clientIdAt(final int index) {

        if (index < 0 || index >= items.size()) {

            throw new IndexOutOfBoundsException("index " + index + " out of range for " + items.size() + " items");
        }

        if (clientIds == null) {

            return null;
        }
        return clientIds.get(index);
    }

    /**
     * Returns whether this request carries no items.
     *
     * @return {@code true} when {@link #items()} is empty.
     */
    public boolean isEmpty() {

        return items.isEmpty();
    }

    /**
     * Returns whether strict handling is in effect — the
     * all-or-nothing semantics {@code Prefer: handling=strict}
     * requests: any per-item failure rejects the whole request
     * rather than committing the successful siblings.
     *
     * @return {@code true} when {@link #strictHandling()} is
     *         {@code Boolean.TRUE}.
     */
    public boolean strict() {

        return Boolean.TRUE.equals(strictHandling);
    }

    /**
     * Returns this request unchanged when it already carries an
     * explicit {@link #strictHandling()} value (the request body's
     * {@code strictHandling} field always wins), otherwise a copy
     * whose {@code strictHandling} is set to {@code preferHeaderValue}
     * — the {@code Prefer: handling=…} header parsed by the
     * controller. Lets the controller fold the header default into
     * the request in a single call before delegating to the
     * service.
     *
     * @param  preferHeaderValue the strict-handling value parsed
     *                           from the {@code Prefer:} header
     *                           ({@code Boolean.TRUE} for
     *                           {@code handling=strict},
     *                           {@code Boolean.FALSE} for
     *                           {@code handling=lenient}), or
     *                           {@code null} when the header was
     *                           absent.
     * @return                   this request, or a copy with the
     *                           effective strict-handling value.
     */
    public BulkRequest<T> withEffectiveStrictHandling(@Nullable final Boolean preferHeaderValue) {

        if (strictHandling != null) {

            return this;
        }
        return new BulkRequest<>(items, clientIds, strategyOverride, preferHeaderValue);
    }

    /**
     * Returns a new request whose items are this request's items
     * mapped through {@code mapper}, preserving the client ids,
     * strategy override, and strict-handling flag. The primary
     * use is folding inbound DTOs to domain models (or back) in an
     * input adapter without losing the per-request metadata.
     *
     * @param  <R>    the mapped item type.
     * @param  mapper the per-item transformation; must not return
     *                {@code null}.
     * @return        a request carrying the mapped items and the
     *                original metadata.
     */
    public <R> BulkRequest<R> map(final Function<? super T, ? extends R> mapper) {

        final List<R> mapped = new ArrayList<>(items.size());

        for (final T item: items) {

            mapped.add(mapper.apply(item));
        }
        return new BulkRequest<>(mapped, clientIds, strategyOverride, strictHandling);
    }
}
