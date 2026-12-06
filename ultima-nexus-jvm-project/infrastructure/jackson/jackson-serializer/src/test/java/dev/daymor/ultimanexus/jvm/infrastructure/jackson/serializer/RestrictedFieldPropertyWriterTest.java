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

package dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import dev.daymor.ultimanexus.jvm.annotation.MaskFunction;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientWire;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RestrictedFieldPropertyWriter} pinning two
 * read-side branches the higher-level serializer tests do not cover.
 *
 * <p>
 * Both branches concern unauthorized reads of a restricted property
 * configured with a rendering mask strategy (e.g.
 * {@link MaskStrategy#FULL}, not {@link MaskStrategy#EXCLUDE}). The
 * writer is expected to:
 * </p>
 * <ul>
 * <li>fully omit the property from the JSON output when the
 * configured mask applier returns {@code null} — protects against a
 * serializer emitting the literal {@code "null"} token (which
 * downstream parsers might interpret as a deliberate clear value);
 * </li>
 * <li>treat an authenticated principal carrying an empty role set
 * as unauthorized — the inner {@code isAuthorised()} loop must
 * iterate to false rather than short-circuit on the principal's
 * mere presence.</li>
 * </ul>
 *
 * <p>
 * Both paths are exercised via the public Jackson pipeline (modifier
 * wires the package-private writer onto a bean property), so the
 * tests run as a thin integration of the writer with the deserializer
 * modifier rather than reaching into the package-private constructor.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldPropertyWriterTest {

    /** Role gating the restricted field. */
    private static final String PAYROLL = "PAYROLL";

    /** Restricted property name. */
    private static final String SALARY = "salary";

    /** Body name carried by every fixture serialization. */
    private static final String NAME_VALUE = "Ada";

    /** Salary value plumbed through the fixture. */
    private static final int SALARY_VALUE = 60_000;

    /** Stub principal id. */
    private static final String STUB = "stub";

    /** Unrelated role that does not satisfy the salary gate. */
    private static final String VIEWER = "VIEWER";

    private static JsonMapper newMapperWithNullMask(final SecurityContextAccessor accessor) {

        final BiFunction<String, MaskFunction, String> nullMask = (value, fn) -> null;
        return newMapper(accessor, nullMask);
    }

    private static JsonMapper newMapperWithIdentityMask(final SecurityContextAccessor accessor) {

        final BiFunction<String, MaskFunction, String> identityMask = (value, fn) -> "***";
        return newMapper(accessor, identityMask);
    }

    private static JsonMapper newMapper(
        final SecurityContextAccessor accessor, final BiFunction<String, MaskFunction, String> mask) {

        final RestrictedFieldRegistry registry = dto -> {

            if (dto.equals(PayrollDto.class)) {

                return Map.of(SALARY,
                    new RuntimeRestrictedFieldConfig(Set.of(PAYROLL), true, false, MaskStrategy.FULL));
            }
            return Map.of();
        };
        final SimpleModule module = new SimpleModule("RestrictedFieldPropertyWriterTest");
        module.setSerializerModifier(new RestrictedFieldSerializerModifier(registry, accessor, mask));
        return JsonMapper.builder().addModule(module).build();
    }

    @Nested
    class WriteMaskedWithNullMaskApplier {

        @Test
        void shouldOmitPropertyWhenMaskApplierReturnsNull() {

            // Arrange — principal lacks PAYROLL, so the salary
            // property routes into writeMasked; the mask applier
            // returns null to assert the property is dropped from
            // the output object entirely.
            final StubAccessor accessor = new StubAccessor(Set.of());
            final JsonMapper mapper = newMapperWithNullMask(accessor);

            // Act
            final String json = mapper.writeValueAsString(new PayrollDto(NAME_VALUE, SALARY_VALUE));

            // Assert
            assertThat(json).doesNotContain(SALARY).contains(NAME_VALUE);
        }
    }

    @Nested
    class ClientWireExchange {

        @Test
        void shouldWriteRestrictedPropertyInFullWhenSerializationIsMarkedAsClientWire() {

            final StubAccessor accessor = new StubAccessor(Set.of());
            final JsonMapper mapper = newMapperWithIdentityMask(accessor);

            final String json = mapper.writer()
                .withAttribute(ClientWire.ATTRIBUTE, Boolean.TRUE)
                .writeValueAsString(new PayrollDto(NAME_VALUE, SALARY_VALUE));

            assertThat(json).contains(String.valueOf(SALARY_VALUE)).doesNotContain("***");
        }

        @Test
        void shouldStillMaskRestrictedPropertyWhenSerializationIsNotMarked() {

            final StubAccessor accessor = new StubAccessor(Set.of());
            final JsonMapper mapper = newMapperWithIdentityMask(accessor);

            final String json = mapper.writeValueAsString(new PayrollDto(NAME_VALUE, SALARY_VALUE));

            assertThat(json).contains("***").doesNotContain(String.valueOf(SALARY_VALUE));
        }
    }

    @Nested
    class IsAuthorisedWithEmptyRoles {

        @Test
        void shouldTreatPrincipalWithEmptyRolesAsUnauthorised() {

            // Arrange — principal is present (Optional.of) but
            // currentRoles() is empty; the field requires PAYROLL,
            // so the inner loop iterates zero times and returns
            // false, routing to writeMasked which renders with the
            // FULL mask.
            final StubAccessor accessor = new StubAccessor(Set.of());
            final JsonMapper mapper = newMapperWithIdentityMask(accessor);

            // Act
            final String json = mapper.writeValueAsString(new PayrollDto(NAME_VALUE, SALARY_VALUE));

            // Assert — masked, not the raw integer.
            assertThat(json).contains(SALARY).doesNotContain(String.valueOf(SALARY_VALUE));
        }

        @Test
        void shouldTreatPrincipalCarryingUnrelatedRoleAsUnauthorised() {

            // Arrange — principal has a role, but not PAYROLL; the
            // inner loop iterates the unrelated VIEWER, finds no
            // match, and returns false.
            final StubAccessor accessor = new StubAccessor(Set.of(VIEWER));
            final JsonMapper mapper = newMapperWithIdentityMask(accessor);

            // Act
            final String json = mapper.writeValueAsString(new PayrollDto(NAME_VALUE, SALARY_VALUE));

            // Assert
            assertThat(json).contains(SALARY).doesNotContain(String.valueOf(SALARY_VALUE));
        }
    }

    /**
     * Bean fixture exposing the restricted salary property via
     * standard JavaBean getters so Jackson's bean-style serializer
     * pipeline kicks in (records take a different path that omits
     * the property writer chain).
     */
    static final class PayrollDto {

        /** Unrestricted display name. */
        private final String name;

        /** Restricted salary cents. */
        private final Integer salary;

        PayrollDto(final String name, final Integer salary) {

            this.name = name;
            this.salary = salary;
        }

        public String getName() {

            return name;
        }

        public Integer getSalary() {

            return salary;
        }
    }

    /** Stub accessor returning a fixed role set wrapped in a Principal. */
    private static final class StubAccessor implements SecurityContextAccessor {

        /** Mutable role set surfaced through {@link #currentRoles()}. */
        private final AtomicReference<Set<String>> roles;

        StubAccessor(final Set<String> initial) {

            this.roles = new AtomicReference<>(Set.copyOf(initial));
        }

        @Override
        public Optional<Principal> currentPrincipal() {

            return Optional.of(new Principal(STUB, STUB, roles.get(), Map.of()));
        }

        @Override
        public boolean hasRole(final String role) {

            return roles.get().contains(role);
        }

        @Override
        public Set<String> currentRoles() {

            return roles.get();
        }
    }
}
