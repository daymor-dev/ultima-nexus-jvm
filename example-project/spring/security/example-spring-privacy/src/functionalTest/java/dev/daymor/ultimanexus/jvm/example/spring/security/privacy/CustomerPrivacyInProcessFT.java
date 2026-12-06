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

package dev.daymor.ultimanexus.jvm.example.spring.security.privacy;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.example.spring.security.privacy.persistence.CustomerEntity;
import dev.daymor.ultimanexus.jvm.example.spring.security.privacy.persistence.CustomerRepository;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.PrivacyPortBeans;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves the subject-access rule holds for every in-process caller of the subject-data port, not only the generated
 * routes.
 *
 * <p>
 * A frontend privacy page, a GraphQL resolver, a gRPC service or a job reaches the data through the injected
 * {@link SubjectDataPort} with no controller in front of it. The caller here is the security context the test sets, as
 * a transport's filter chain would, and every refusal is paired with an assertion that the data is untouched, because
 * a port that erased and then complained would pass a check on the exception alone.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class CustomerPrivacyInProcessFT {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The role the privacy routes admit besides the subject. */
    private static final String ADMIN = "ADMIN";

    /** The role an ordinary signed-in user holds. */
    private static final String USER = "USER";

    /** The name the seeded customer carries. */
    private static final String NAME = "Ada Lovelace";

    /** The email the seeded customer carries. */
    private static final String EMAIL = "ada@example.com";

    /** The name an anonymizing erasure writes over the customer's name. */
    private static final String REDACTED_NAME = "REDACTED";

    /** The port every in-process caller injects. */
    @Autowired
    private SubjectDataPort port;

    /** The undisclosed port a trusted system caller injects by name. */
    @Autowired
    @Qualifier(PrivacyPortBeans.RAW_SUBJECT_DATA_PORT)
    private SubjectDataPort rawPort;

    /** Seeds and reads back the customers. */
    @Autowired
    private CustomerRepository customerRepository;

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRefuseTheExportOfAnotherSubjectWhenTheCallerIsSignedInButNotAdmitted() {

        final UUID customer = seedCustomer();

        try {

            signInAs(UUID.randomUUID().toString(), USER);

            assertThatThrownBy(() -> port.export(subject(customer))).isInstanceOf(SubjectAccessDeniedException.class)
                .hasMessageNotContaining(EMAIL);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldRefuseAndNotEraseAnotherSubjectWhenTheCallerIsSignedInButNotAdmitted() {

        final UUID customer = seedCustomer();

        try {

            signInAs(UUID.randomUUID().toString(), USER);

            assertThatThrownBy(() -> port.erase(subject(customer), ErasureStrategy.ANONYMIZE))
                .isInstanceOf(SubjectAccessDeniedException.class);

            assertThat(customerRepository.findById(customer)).get().extracting(CustomerEntity::getName).isEqualTo(NAME);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldAskForSignInAndNotEraseWhenNobodyIsSignedIn() {

        final UUID customer = seedCustomer();

        try {

            assertThatThrownBy(() -> port.erase(subject(customer), ErasureStrategy.ANONYMIZE))
                .isInstanceOf(SubjectAuthenticationRequiredException.class);

            assertThat(customerRepository.findById(customer)).get().extracting(CustomerEntity::getName).isEqualTo(NAME);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldExportAndEraseTheirOwnDataWhenTheCallerIsTheSubject() {

        final UUID customer = seedCustomer();

        try {

            signInAs(customer.toString(), USER);

            assertThat(port.export(subject(customer)).isEmpty()).isFalse();
            port.erase(subject(customer), ErasureStrategy.ANONYMIZE);

            assertThat(customerRepository.findById(customer)).get()
                .extracting(CustomerEntity::getName)
                .isEqualTo(REDACTED_NAME);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldExportAnotherSubjectsDataWhenTheCallerHoldsTheRoleTheEntityAdmits() {

        final UUID customer = seedCustomer();

        try {

            signInAs("privacy-admin", ADMIN);

            assertThat(port.export(subject(customer)).isEmpty()).isFalse();
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldLeaveTheRawPortOpenToTrustedSystemCallerWithNoSignedInUser() {

        final UUID customer = seedCustomer();

        try {

            assertThat(rawPort.export(subject(customer)).isEmpty()).isFalse();
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    private static SubjectRef subject(final UUID customer) {

        return SubjectRef.of(CUSTOMER, customer.toString());
    }

    private static void signInAs(final String subject, final String role) {

        SecurityContextHolder.setContext(new SecurityContextImpl(UsernamePasswordAuthenticationToken
            .authenticated(subject, "n/a", AuthorityUtils.createAuthorityList(role))));
    }

    private UUID seedCustomer() {

        return customerRepository.save(CustomerEntity.builder().name(NAME).email(EMAIL).build()).getId();
    }
}
