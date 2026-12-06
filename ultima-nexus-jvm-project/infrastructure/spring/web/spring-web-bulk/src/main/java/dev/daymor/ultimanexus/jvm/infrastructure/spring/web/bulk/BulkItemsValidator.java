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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import jakarta.validation.groups.Default;

import org.springframework.validation.Errors;
import org.springframework.validation.SmartValidator;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;

/**
 * Validates every item of a bulk envelope with the groups its single-row
 * peer uses, naming each rejected field by the item's position.
 *
 * <p>
 * A bulk envelope carries its items in {@link BulkRequest#items()}, a
 * transport-neutral contract with no Bean Validation cascade marker, so
 * validating the envelope alone checks none of them. This validator is the
 * cascade: registered on the request-body binder of a bulk endpoint, it runs
 * the application's item validator over each item under the nested path
 * {@code items[i]}, so a rejection reads {@code items[2].name} — the same
 * {@code 400 Bad Request} problem detail a single create answers with, with
 * the index added. Because it runs while the body is bound, an invalid item
 * rejects the whole request before any item reaches the service, so nothing is
 * written.
 * </p>
 *
 * <p>
 * The groups come from the request-body parameter's validation hints — a
 * bulk create declares the default group plus {@code RequiredOnCreate}, a bulk
 * replace the default group only — with the default group replaced by the
 * controller's own declared groups when it declares any, exactly as the
 * single-row create and update resolve theirs.
 * </p>
 *
 * {@snippet :
 *
 * BulkItemsValidator validator = new BulkItemsValidator(itemValidator, List.of(Strict.class));
 * validator.validate(bulkRequest, bindingResult, Default.class, RequiredOnCreate.class);
 * // bindingResult now names "items[2].name" for the third item's blank name
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkRequest
 * @since  0.9.0
 */
public final class BulkItemsValidator implements SmartValidator {

    /** The envelope property the item paths are nested under. */
    private static final String ITEMS_PATH = "items";

    /** The validator applied to each item. */
    private final SmartValidator itemValidator;

    /** The controller's declared groups replacing the default group; empty when it declares none. */
    private final List<Class<?>> declaredGroups;

    /**
     * Creates a validator applying {@code itemValidator} to each item.
     *
     * @param itemValidator  the application's item validator, never
     *                       {@code null}.
     * @param declaredGroups the validation groups the controller declares in
     *                       place of the default group, empty when it declares
     *                       none; never {@code null}.
     */
    public BulkItemsValidator(final SmartValidator itemValidator, final List<Class<?>> declaredGroups) {

        this.itemValidator = Objects.requireNonNull(itemValidator, "itemValidator");
        this.declaredGroups = List.copyOf(declaredGroups);
    }

    /**
     * Returns whether {@code clazz} is a bulk envelope.
     *
     * @param  clazz the candidate target type.
     * @return       {@code true} for {@link BulkRequest} and its subtypes.
     */
    @Override
    public boolean supports(final Class<?> clazz) {

        return BulkRequest.class.isAssignableFrom(clazz);
    }

    /**
     * Validates every item with the default group — or the controller's
     * declared groups when it declares any.
     *
     * @param target the bulk envelope.
     * @param errors the binding result collecting the rejections.
     */
    @Override
    public void validate(final Object target, final Errors errors) {

        validate(target, errors, new Object[0]);
    }

    /**
     * Validates every item with the groups resolved from
     * {@code validationHints}, nesting each rejection under
     * {@code items[i]}.
     *
     * @param target          the bulk envelope.
     * @param errors          the binding result collecting the rejections.
     * @param validationHints the request-body parameter's validation groups;
     *                        empty for the default group.
     */
    @Override
    public void validate(final Object target, final Errors errors, final Object... validationHints) {

        if (!(target instanceof final BulkRequest<?> request)) {

            return;
        }
        final Object[] groups = resolveGroups(validationHints);
        final List<?> items = request.items();

        for (int index = 0; index < items.size(); index++) {

            errors.pushNestedPath(ITEMS_PATH + '[' + index + ']');
            itemValidator.validate(items.get(index), errors, groups);
            errors.popNestedPath();
        }
    }

    private Object[] resolveGroups(final Object... validationHints) {

        if (declaredGroups.isEmpty()) {

            return validationHints;
        }
        final Set<Object> groups = new LinkedHashSet<>();

        if (validationHints.length == 0) {

            groups.addAll(declaredGroups);
        }

        for (final Object hint: validationHints) {

            if (Default.class.equals(hint)) {

                groups.addAll(declaredGroups);
            } else {

                groups.add(hint);
            }
        }
        return groups.toArray();
    }
}
