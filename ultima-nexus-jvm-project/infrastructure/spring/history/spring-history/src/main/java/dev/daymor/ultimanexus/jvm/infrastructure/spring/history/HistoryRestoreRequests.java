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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.node.ObjectNode;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Builds the replace request that puts an entity back to a recorded revision.
 *
 * <p>
 * Restoring is an ordinary replace of the entity, so it is validated, authorised, version-checked and recorded as a new
 * revision exactly like an edit: this class only writes the request body a careful client would send. It starts from
 * the entity as the caller reads it now, so every field the trail does not cover keeps its current value — a
 * relationship, the identifier, the version. It then puts back the restorable fields the revision recorded, drops the
 * withheld fields, and reads the result as the entity's request type through the application's own mapper, so a
 * value is converted, and a restricted field is refused, exactly as for a request that came over the wire.
 * </p>
 *
 * <p>
 * A withheld field is one under a field restriction: leaving it out of a replace keeps its stored value, and putting
 * it back would write a value the caller may not see or set. A restorable field the revision did not record keeps
 * its current value. A revision that records a delete has no state to put back and is refused.
 * </p>
 *
 * {@snippet :
 *
 * OrderRequest request = restoreRequests.restoredRequest(currentOrder, revision, Set.of("reference", "note"),
 *     Set.of("discount"), OrderRequest.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryRecord
 * @since  0.9.0
 */
public final class HistoryRestoreRequests {

    /** The start of every refusal, which names the revision. */
    private static final String REVISION = "Revision ";

    /** The application's mapper, which reads the request as the wire would. */
    private final ObjectMapper objectMapper;

    /** The application's bean validator, which checks the request as a replace would, or {@code null} without one. */
    @Nullable
    private final Validator validator;

    /**
     * Creates the builder.
     *
     * @param objectMapper the application's mapper, never {@code null}.
     * @param validator    the application's bean validator, or {@code null} in an application without bean
     *                     validation, where a replace is not validated either.
     */
    public HistoryRestoreRequests(final ObjectMapper objectMapper, final @Nullable Validator validator) {

        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.validator = validator;
    }

    /**
     * Builds the validated replace request that puts the entity back to the revision.
     *
     * @param  <IN>                  the entity's request type.
     * @param  current               the entity as the caller reads it now, never {@code null}.
     * @param  revision              the revision to put back, its state rebuilt, never {@code null}.
     * @param  restorable            the request fields a revision may put back.
     * @param  withheld              the request fields a restore leaves out so they keep their stored value.
     * @param  requestType           the entity's request type.
     * @return                       the request.
     * @throws InvalidInputException when the revision records a delete, its values no longer fit the request, or the
     *                               restored request is not valid.
     */
    public <IN> IN restoredRequest(
        final Object current, final HistoryRecord revision, final Set<String> restorable, final Set<String> withheld,
        final Class<IN> requestType) {

        if (revision.kind() == EventType.DELETED) {

            throw new InvalidInputException(
                REVISION + revision.revision() + " records a delete, so it holds no state to restore");
        }

        final ObjectNode body = restoredBody(current, revision, restorable, withheld);
        final IN request = readRequest(body, responseOnly(body, revision, restorable, withheld), revision, requestType);

        if (validator == null) {

            return request;
        }

        final Set<ConstraintViolation<IN>> violations = validator.validate(request);

        if (!violations.isEmpty()) {

            throw new InvalidInputException(
                REVISION + revision.revision() + " cannot be restored: " + describe(violations));
        }
        return request;
    }

    // The body starts from the response, which carries members a request has no place for (the identifier, the
    // version, links): those are skipped by name for this one read, while a recorded value for a member the request
    // lacks stays an error under the application's own unknown-property setting, which is left untouched.
    private <IN> IN readRequest(
        final ObjectNode body, final Set<String> responseOnly, final HistoryRecord revision,
        final Class<IN> requestType) {

        try {

            return objectMapper.readerFor(requestType).withHandler(new SkipNamed(responseOnly)).readValue(body);
        } catch (final JacksonException mismatch) {

            throw new InvalidInputException(
                REVISION + revision.revision() + " cannot be restored: its recorded values no longer fit the entity",
                mismatch);
        }
    }

    private ObjectNode restoredBody(
        final Object current, final HistoryRecord revision, final Set<String> restorable, final Set<String> withheld) {

        final JsonNode currentTree = objectMapper.valueToTree(current);

        if (!(currentTree instanceof final ObjectNode body)) {

            throw new IllegalArgumentException("The current " + revision.entityType() + " is not a JSON object");
        }
        body.remove(withheld);
        restorable.stream()
            .filter(field -> revision.state().containsKey(field) && !withheld.contains(field))
            .forEach(field -> body.set(field, objectMapper.valueToTree(revision.state().get(field))));
        return body;
    }

    private static Set<String> responseOnly(
        final ObjectNode body, final HistoryRecord revision, final Set<String> restorable, final Set<String> withheld) {

        final Set<String> names = new HashSet<>(body.propertyNames());
        names.removeIf(
            name -> restorable.contains(name) && revision.state().containsKey(name) && !withheld.contains(name));
        return names;
    }

    private static <IN> String describe(final Set<ConstraintViolation<IN>> violations) {

        return violations.stream()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .sorted(Comparator.naturalOrder())
            .collect(Collectors.joining(", "));
    }

    /** Skips the response-only members of the restored body and leaves every other unknown member to the mapper. */
    private static final class SkipNamed extends DeserializationProblemHandler {

        /** The member names to skip. */
        private final Set<String> names;

        private SkipNamed(final Set<String> names) {

            super();
            this.names = names;
        }

        @Override
        public boolean handleUnknownProperty(
            final DeserializationContext context, final JsonParser parser, final ValueDeserializer<?> deserializer,
            final Object beanOrClass, final String propertyName) {

            if (!names.contains(propertyName)) {

                return false;
            }
            parser.skipChildren();
            return true;
        }
    }
}
