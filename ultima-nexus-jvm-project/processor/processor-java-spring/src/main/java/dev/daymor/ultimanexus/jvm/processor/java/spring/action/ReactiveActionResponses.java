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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ResponseCode;

/**
 * The OpenAPI responses a reactive action endpoint documents.
 *
 * <p>
 * The success answer follows the action's shape, and the refusals follow what can refuse it: a body or filter, the
 * roles it requires, an absent target, the state machine and the affected-row cap.
 * </p>
 *
 * {@snippet :
 *
 * Set<ResponseCode> codes = new ReactiveActionResponses(metadata).of(action);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveActionResponses {

    /** The status code of a successful answer. */
    private static final int STATUS_OK = 200;

    /** The status code of a created entity. */
    private static final int STATUS_CREATED = 201;

    /** The status code of an answer without a body. */
    private static final int STATUS_NO_CONTENT = 204;

    /** The description of a successful run. */
    private static final String RAN = "The action ran";

    /** The status code of a refused request. */
    private static final int STATUS_BAD_REQUEST = 400;

    /** The status code of an unauthenticated request. */
    private static final int STATUS_UNAUTHORIZED = 401;

    /** The status code of a forbidden request. */
    private static final int STATUS_FORBIDDEN = 403;

    /** The status code of a missing target. */
    private static final int STATUS_NOT_FOUND = 404;

    /** The status code of a refused state change. */
    private static final int STATUS_CONFLICT = 409;

    /** The status code of a write refused by a bound. */
    private static final int STATUS_UNPROCESSABLE = 422;

    /** The status code of an unexpected failure. */
    private static final int STATUS_SERVER_ERROR = 500;

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /**
     * Creates the responses of one entity's actions.
     *
     * @param metadata the entity metadata.
     */
    ReactiveActionResponses(final EntityMetadata metadata) {

        this.metadata = metadata;
    }

    Set<ResponseCode> of(final ActionDescriptor action) {

        final Set<ResponseCode> codes = new LinkedHashSet<>();
        codes.add(success(action));

        if (!action.parameters().isEmpty() || action.isBulk()) {

            codes.add(ResponseCode.problem(STATUS_BAD_REQUEST, "The request body or filter is not valid"));
        }

        if (!action.roles().isEmpty() && metadata.dtoContext().securityConfig().enabled()) {

            codes.add(ResponseCode.problem(STATUS_UNAUTHORIZED, "Authentication is required"));
            codes.add(ResponseCode.problem(STATUS_FORBIDDEN, "The caller lacks a role this action requires"));
        }

        if (action.operatesOnTarget()) {

            codes
                .add(ResponseCode.problem(STATUS_NOT_FOUND, "No entity with that identifier is visible to the caller"));
        }

        if (metadata.hasStateMachine() && action.persistsResult()) {

            codes.add(ResponseCode.problem(STATUS_CONFLICT,
                "The action would change the state the entity's state machine owns"));
        }

        unprocessable(action).ifPresent(codes::add);
        codes.add(ResponseCode.problem(STATUS_SERVER_ERROR, "The action failed unexpectedly"));
        return codes;
    }

    // A bulk action is refused by its row cap; an action that saves its result also refuses a key reused with
    // another body.
    private static Optional<ResponseCode> unprocessable(final ActionDescriptor action) {

        final boolean replays = action.idempotent() && action.persistsResult();
        final String cap = "The filter matches more rows than one action may write";
        final String reuse = "the Idempotency-Key was used with another request body";
        final String description;

        if (action.isBulk() && replays) {

            description = cap + ", or " + reuse;
        } else if (action.isBulk()) {

            description = cap;
        } else if (replays) {

            description = "The Idempotency-Key was already used with another request body";
        } else {

            description = "";
        }
        return Optional.of(description)
            .filter(text -> !text.isEmpty())
            .map(text -> ResponseCode.problem(STATUS_UNPROCESSABLE, text));
    }

    private ResponseCode success(final ActionDescriptor action) {

        return switch (action.shape()) {

            case VOID -> ResponseCode.bodyless(STATUS_NO_CONTENT, RAN);
            case STATIC_FACTORY -> ResponseCode.bodyless(STATUS_CREATED, "The entity was created; Location names it");
            case BULK_MUTATION -> ResponseCode.bulkResult(STATUS_OK, "The action ran over every matching row");
            default -> ResponseCode.bodyless(STATUS_OK, RAN);
        };
    }
}
