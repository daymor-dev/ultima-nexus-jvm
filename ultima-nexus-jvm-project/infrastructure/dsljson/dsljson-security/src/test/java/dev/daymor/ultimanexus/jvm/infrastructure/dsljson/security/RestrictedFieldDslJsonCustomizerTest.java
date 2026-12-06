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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskFunction;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.security.EnumerableRestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RestrictedFieldDslJsonCustomizer} and the
 * {@link RestrictedFieldWriteObject} / {@link RestrictedFieldReadObject}
 * wrappers it installs.
 *
 * <p>
 * Drives a real {@link DslJson} engine with a real DTO so the tests
 * exercise the round-trip masking behaviour rather than just the
 * lookup wiring.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldDslJsonCustomizerTest {

    /** Identity of the stub principal used when a role is granted. */
    private static final String STUB_ID = "stub";

    /** Read-side role for {@code taxId}. */
    private static final String ADMIN = "ADMIN";

    /** Write-side role for {@code salary}. */
    private static final String PAYROLL = "PAYROLL";

    /** Read-restricted record component. */
    private static final String TAX_ID = "taxId";

    /** Write-restricted record component. */
    private static final String SALARY = "salary";

    /** Plain-text tax id used to assert masked vs unmasked output. */
    private static final String FULL_TAX_ID = "1234567890";

    /** Plain-text salary value present in both authorised and unauthorised paths. */
    private static final String FULL_SALARY = "60000";

    /** Tail length preserved by the LAST_FOUR test mask. */
    private static final int LAST_FOUR_TAIL = 4;

    /** Mutable accessor reset by each test before exercising the serializer. */
    private StubAccessor accessor;

    /** DSL-JSON engine wired with the {@code @RestrictedField} customizer. */
    private DslJson<Object> dslJson;

    /** Adapter wrapping the engine; exercised by the read-side tests. */
    private DslJsonSerializer serializer;

    @BeforeEach
    void setUp() {

        accessor = new StubAccessor();
        dslJson = new DslJson<>(Settings.withRuntime());
        final Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> registry = new LinkedHashMap<>();
        registry.put(Employee.class,
            Map.of(TAX_ID, new RuntimeRestrictedFieldConfig(Set.of(ADMIN), true, false, MaskStrategy.LAST_FOUR), SALARY,
                new RuntimeRestrictedFieldConfig(Set.of(PAYROLL), false, true, MaskStrategy.EXCLUDE)));
        final BiFunction<String, MaskFunction, String> applier = (value, strategy) -> {

            if (strategy == MaskStrategy.EXCLUDE) {

                return null;
            }
            return "***" + value.substring(value.length() - LAST_FOUR_TAIL);
        };
        new RestrictedFieldDslJsonCustomizer(new StubRegistry(registry), accessor, applier).customize(dslJson);
        serializer = new DslJsonSerializer(dslJson);
    }

    @Test
    void shouldPassThroughWhenAllReadGatesAuthorised() {

        accessor.grant(ADMIN, PAYROLL);
        final Employee employee = new Employee("Ada", FULL_TAX_ID, FULL_SALARY);

        final String json = new String(serializer.serialize(employee), StandardCharsets.UTF_8);

        assertThat(json).contains(jsonPair(TAX_ID, FULL_TAX_ID)).contains(jsonPair(SALARY, FULL_SALARY));
    }

    @Test
    void shouldMaskTaxIdWhenPrincipalLacksAdminRole() {

        accessor.grant(PAYROLL);
        final Employee employee = new Employee("Ada", FULL_TAX_ID, FULL_SALARY);

        final String json = new String(serializer.serialize(employee), StandardCharsets.UTF_8);

        assertThat(json).contains(jsonPair(TAX_ID, "***7890")).contains(jsonPair(SALARY, FULL_SALARY));
    }

    private static String jsonPair(final String key, final String value) {

        return "\"" + key + "\":\"" + value + "\"";
    }

    @Test
    void shouldAcceptRequestBodyWhenAllWriteGatesAuthorised() throws IOException {

        accessor.grant(PAYROLL);
        final byte[] body = "{\"name\":\"Ada\",\"taxId\":\"X\",\"salary\":\"42\"}".getBytes(StandardCharsets.UTF_8);

        final Employee parsed = dslJson.deserialize(Employee.class, new ByteArrayInputStream(body));

        assertThat(parsed).isNotNull();
        assertThat(parsed.salary()).isEqualTo("42");
    }

    @Test
    void shouldReject403WhenPrincipalLacksWriteRoleOnPresentField() {

        accessor.grant();
        final byte[] body = "{\"name\":\"Ada\",\"salary\":\"42\"}".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> dslJson.deserialize(Employee.class, new ByteArrayInputStream(body)))
            .isInstanceOf(RestrictedFieldWriteException.class)
            .hasMessageContaining(SALARY);
    }

    @Test
    void shouldAcceptRequestBodyWhenWriteFieldAbsent() throws IOException {

        accessor.grant();
        final byte[] body = "{\"name\":\"Ada\",\"taxId\":\"X\"}".getBytes(StandardCharsets.UTF_8);

        final Employee parsed = dslJson.deserialize(Employee.class, new ByteArrayInputStream(body));

        assertThat(parsed).isNotNull();
        assertThat(parsed.salary()).isNull();
    }

    @Test
    void shouldSkipInstallationWhenRegistryIsNotEnumerable() {

        final DslJson<Object> fresh = new DslJson<>(Settings.withRuntime());
        new RestrictedFieldDslJsonCustomizer(dtoType -> Map.of(), accessor, (value, strategy) -> value)
            .customize(fresh);

        assertThat(fresh.tryFindWriter(Employee.class)).isNotNull();
    }

    /**
     * Minimal test DTO carrying two restricted fields under
     * different gating policies.
     *
     * @param name   the public name
     * @param taxId  the read-restricted tax id
     * @param salary the write-restricted salary
     */
    public record Employee(String name, String taxId, String salary) {
        // record body intentionally empty
    }

    /**
     * In-memory {@link EnumerableRestrictedFieldRegistry} backing
     * the customizer.
     */
    private static final class StubRegistry implements EnumerableRestrictedFieldRegistry {

        /** Immutable snapshot of every restricted DTO entry. */
        private final Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> snapshot;

        StubRegistry(final Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> snapshot) {

            this.snapshot = snapshot;
        }

        @Override
        public Map<String, RuntimeRestrictedFieldConfig> forDto(final Class<?> dtoType) {

            return snapshot.getOrDefault(dtoType, Map.of());
        }

        @Override
        public Iterable<Map.Entry<Class<?>, Map<String, RuntimeRestrictedFieldConfig>>> allEntries() {

            return snapshot.entrySet();
        }
    }

    /**
     * Tiny mutable {@link SecurityContextAccessor} that grants the
     * exact role set passed to {@link #grant(String...)} for the
     * duration of a test.
     */
    private static final class StubAccessor implements SecurityContextAccessor {

        /** Mutable role set replaced by each {@link #grant(String...)} call. */
        private final List<String> roles = new ArrayList<>();

        void grant(final String... granted) {

            roles.clear();
            roles.addAll(List.of(granted));
        }

        @Override
        public Optional<Principal> currentPrincipal() {

            // A caller holding roles is by definition authenticated; reporting
            // no principal here would contradict hasRole and let a test pass
            // against behaviour no real accessor can produce.
            if (roles.isEmpty()) {

                return Optional.empty();
            }
            return Optional.of(new Principal(STUB_ID, STUB_ID, Set.copyOf(roles), Map.of()));
        }

        @Override
        public boolean hasRole(final String role) {

            return roles.contains(role);
        }

        @Override
        public Set<String> currentRoles() {

            return Set.copyOf(roles);
        }
    }
}
