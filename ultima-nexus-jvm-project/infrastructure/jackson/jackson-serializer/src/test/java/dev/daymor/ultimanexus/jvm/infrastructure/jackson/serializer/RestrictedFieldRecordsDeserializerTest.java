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

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientWire;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pins the records-deserializer write-guard: record types bind
 * through Jackson's {@code PropertyBasedCreator} path, which does
 * not trigger the bean-style {@code updateBuilder} hook. The guard
 * is therefore installed on each restricted creator-property's
 * value-deserializer so that the field-level write check runs as
 * soon as Jackson decodes a value for the property, regardless of
 * whether the target type is a bean or a record.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldRecordsDeserializerTest {

    /** Role that gates the salary write on the record fixture. */
    private static final String PAYROLL = "PAYROLL";

    /** The restricted-field name used in the fixture. */
    private static final String SALARY = "salary";

    /** Stub principal identifier. */
    private static final String STUB = "stub";

    /** Salary value plumbed through the fixture. */
    private static final int SALARY_VALUE = 60_000;

    /** Body that supplies the restricted salary component. */
    private static final String BODY_WITH_SALARY = "{\"name\":\"Ada\",\"salary\":60000}";

    /** The component masked on read for everyone but ADMIN. */
    private static final String TAX_ID = "taxId";

    /** Role reading the tax id in full. */
    private static final String ADMIN = "ADMIN";

    /** A real tax id. */
    private static final String REAL_TAX_ID = "123456789";

    /** What a principal without ADMIN reads of {@link #REAL_TAX_ID}. */
    private static final String MASKED_TAX_ID = "***6789";

    /** The opening of the bodies carrying a tax id. */
    private static final String BODY_PREFIX = "{\"name\":\"Ada\",\"taxId\":\"";

    /** Body re-saving the masked read-model. */
    private static final String BODY_WITH_MASKED_TAX_ID = BODY_PREFIX + MASKED_TAX_ID + "\"}";

    /** Body supplying a real tax id. */
    private static final String BODY_WITH_REAL_TAX_ID = BODY_PREFIX + REAL_TAX_ID + "\"}";

    /** Body that omits the restricted salary component. */
    private static final String BODY_WITHOUT_SALARY = "{\"name\":\"Ada\"}";

    @Test
    void shouldRejectRestrictedFieldWriteOnRecordWhenPrincipalLacksRole() {

        final StubAccessor accessor = new StubAccessor(Set.of());
        final JsonMapper mapper = newMapper(accessor);

        assertThatThrownBy(() -> mapper.readValue(BODY_WITH_SALARY, PayrollRecord.class)).rootCause()
            .isInstanceOf(RestrictedFieldWriteException.class)
            .hasMessageContaining(SALARY);
    }

    @Test
    void shouldDecodeRestrictedFieldWhenReaderIsMarkedAsClientWire() {

        final StubAccessor accessor = new StubAccessor(Set.of());
        final JsonMapper mapper = newMapper(accessor);

        final PayrollRecord result = mapper.readerFor(PayrollRecord.class)
            .withAttribute(ClientWire.ATTRIBUTE, Boolean.TRUE)
            .readValue(BODY_WITH_SALARY);

        assertThat(result.salary()).isEqualTo(SALARY_VALUE);
    }

    @Test
    void shouldAcceptRestrictedFieldWriteOnRecordWhenPrincipalHoldsRole() {

        final StubAccessor accessor = new StubAccessor(Set.of(PAYROLL));
        final JsonMapper mapper = newMapper(accessor);

        final PayrollRecord result = mapper.readValue(BODY_WITH_SALARY, PayrollRecord.class);

        assertThat(result.salary()).isEqualTo(SALARY_VALUE);
    }

    @Test
    void shouldAcceptUnrelatedFieldsOnRecordWhenRestrictedFieldOmitted() {

        final StubAccessor accessor = new StubAccessor(Set.of());
        final JsonMapper mapper = newMapper(accessor);

        final PayrollRecord result = mapper.readValue(BODY_WITHOUT_SALARY, PayrollRecord.class);

        assertThat(result.name()).isEqualTo("Ada");
        assertThat(result.salary()).isNull();
    }

    @Test
    void shouldRefuseTheMaskThatPrincipalWithoutTheRoleReadsOnRecordAndBean() {

        final JsonMapper mapper = newMapper(new StubAccessor(Set.of()));

        assertThatThrownBy(() -> mapper.readValue(BODY_WITH_MASKED_TAX_ID, TaxRecord.class)).rootCause()
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(TAX_ID);
        assertThatThrownBy(() -> mapper.readValue(BODY_WITH_MASKED_TAX_ID, TaxBean.class)).rootCause()
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(TAX_ID);
    }

    @Test
    void shouldAcceptRealValueOrReaderOfTheFieldInFull() {

        assertThat(newMapper(new StubAccessor(Set.of())).readValue(BODY_WITH_REAL_TAX_ID, TaxRecord.class).taxId())
            .isEqualTo(REAL_TAX_ID);
        final TaxBean bean = newMapper(new StubAccessor(Set.of())).readValue(BODY_WITH_REAL_TAX_ID, TaxBean.class);

        assertThat(bean.describe()).isEqualTo(REAL_TAX_ID);
        assertThat(bean.isFiled()).isTrue();
        assertThat(
            newMapper(new StubAccessor(Set.of(ADMIN))).readValue(BODY_WITH_MASKED_TAX_ID, TaxRecord.class).taxId())
            .isEqualTo(MASKED_TAX_ID);
    }

    @Test
    void shouldDecodeTheMaskWhenReaderIsMarkedAsClientWire() {

        final TaxRecord result = newMapper(new StubAccessor(Set.of())).readerFor(TaxRecord.class)
            .withAttribute(ClientWire.ATTRIBUTE, Boolean.TRUE)
            .readValue(BODY_WITH_MASKED_TAX_ID);

        assertThat(result.taxId()).isEqualTo(MASKED_TAX_ID);
    }

    private static JsonMapper newMapper(final SecurityContextAccessor accessor) {

        final RestrictedFieldRegistry registry = dto -> {

            if (dto.equals(PayrollRecord.class)) {

                return Map.of(SALARY,
                    new RuntimeRestrictedFieldConfig(Set.of(PAYROLL), false, true, MaskStrategy.FULL));
            }

            if (dto.equals(TaxRecord.class) || dto.equals(TaxBean.class)) {

                return Map.of(TAX_ID,
                    new RuntimeRestrictedFieldConfig(Set.of(ADMIN), true, false, MaskStrategy.LAST_FOUR));
            }
            return Map.of();
        };
        final SimpleModule module = new SimpleModule("RestrictedFieldRecordsTest");
        module.setDeserializerModifier(new RestrictedFieldDeserializerModifier(registry, accessor));
        return JsonMapper.builder().addModule(module).build();
    }

    /**
     * Record fixture used to exercise the PropertyBasedCreator
     * path.
     *
     * @param name   the unrestricted name component.
     * @param salary the write-restricted salary component.
     */
    public record PayrollRecord(String name, Integer salary) {
        // Lombok-free record used to exercise the PropertyBasedCreator path.
    }

    /**
     * Record fixture with a component masked on read.
     *
     * @param name  the unrestricted name component.
     * @param taxId the component masked on read.
     */
    public record TaxRecord(String name, String taxId) {
        // Record exercising the PropertyBasedCreator path for the masked-read guard.
    }

    /** Bean fixture with a property masked on read. */
    public static final class TaxBean {

        /** The unrestricted name. */
        private String name = "";

        /** The property masked on read. */
        private String taxId = "";

        boolean isFiled() {

            return !name.isEmpty() && !taxId.isEmpty();
        }

        String describe() {

            return taxId.strip();
        }

        public void setName(final String value) {

            this.name = value;
        }

        public void setTaxId(final String value) {

            this.taxId = value;
        }
    }

    /** Stub accessor returning a fixed role set. */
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
