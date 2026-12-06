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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Refuses a command's create that leaves out a field every new record needs.
 *
 * <p>
 * A REST create is validated against the generated request type, which
 * carries {@code @NotNull(groups = RequiredOnCreate.class)} on each field the
 * client must supply. A command transport writes the domain model — the wire
 * shape its events publish — and that type carries only the constraints the
 * author declared, not the requirement the generator derives. The generated
 * command wiring therefore builds this check from the same fields, so a
 * create a REST client could not make is refused over a broker or the command
 * line too, with the missing fields named the same way.
 * </p>
 *
 * <p>
 * A replacement is never refused: a field it leaves out keeps its stored
 * value, exactly as a REST replacement may omit it.
 * </p>
 *
 * {@snippet :
 *
 * CommandWriteCheck<Payroll> required
 *     = RequiredOnCreateCheck.<Payroll>builder().field("employeeName", Payroll::employeeName).build();
 *
 * required.checkCreate(payroll); // InvalidInputException: "Invalid input: employeeName: must not be null"
 * }
 *
 * @param  <M>    the model type the command writes.
 * @param  fields the required fields, by name, each with the reader of its value.
 * @author        Malcolm Rozé
 * @see           RequiredOnCreate
 * @since         0.9.0
 */
public record RequiredOnCreateCheck<M>(Map<String, Function<M, @Nullable Object>> fields)
    implements CommandWriteCheck<M> {

    /** Opens the description of a refused create, as every validation refusal does. */
    private static final String INVALID_PREFIX = "Invalid input: ";

    /** Follows each missing field's name. */
    private static final String MISSING = ": must not be null";

    /**
     * Canonical constructor copying the fields, keeping their order.
     *
     * @param fields the required fields, by name, each with the reader of its value.
     */
    public RequiredOnCreateCheck {

        fields = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(fields, "fields")));
    }

    /**
     * Starts building the check of a model type.
     *
     * {@snippet :
     *
     * RequiredOnCreateCheck<Payroll> check
     *     = RequiredOnCreateCheck.<Payroll>builder().field("employeeName", Payroll::employeeName).build();
     * }
     *
     * @param  <M> the model type.
     * @return     an empty builder.
     */
    public static <M> Builder<M> builder() {

        return new Builder<>();
    }

    @Override
    public void checkCreate(final M model) {

        final String missing = fields.entrySet()
            .stream()
            .filter(field -> field.getValue().apply(model) == null)
            .map(field -> field.getKey() + MISSING)
            .sorted()
            .collect(Collectors.joining("; "));

        if (!missing.isEmpty()) {

            throw new InvalidInputException(INVALID_PREFIX + missing);
        }
    }

    @Override
    public void checkReplace(final M model) {

        // A replacement keeps the stored value of every field it leaves out.
    }

    @Override
    public void checkPatch(final M model) {

        // A patch keeps the stored value of every field it leaves out.
    }

    /**
     * Collects the required fields of a {@link RequiredOnCreateCheck}.
     *
     * @param <M> the model type.
     */
    public static final class Builder<M> {

        /** The fields collected so far, in declaration order. */
        private final Map<String, Function<M, @Nullable Object>> fields = new LinkedHashMap<>();

        private Builder() {

            // Created through RequiredOnCreateCheck.builder()
        }

        /**
         * Adds a field every new record needs.
         *
         * @param  name   the field's name, as a violation names it.
         * @param  reader reads the field's value from a model.
         * @return        this builder.
         */
        public Builder<M> field(final String name, final Function<M, @Nullable Object> reader) {

            fields.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(reader, "reader"));
            return this;
        }

        /**
         * Returns the check over the fields added.
         *
         * @return the check.
         */
        public RequiredOnCreateCheck<M> build() {

            return new RequiredOnCreateCheck<>(fields);
        }
    }
}
