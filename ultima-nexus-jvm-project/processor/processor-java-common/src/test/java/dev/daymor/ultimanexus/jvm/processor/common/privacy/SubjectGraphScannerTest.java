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

package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import java.util.List;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link SubjectGraphScanner}.
 *
 * <p>
 * These tests exist mainly to hold one property: an entity carrying
 * personal data is either connected to the subject or reported, never
 * silently dropped. A dropped entity would leave an application answering
 * erasure requests it does not actually fulfil.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// PMD reads the mocked diagnostic error(..) verifications below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
class SubjectGraphScannerTest {

    /** The subject entity's simple name. */
    private static final String CUSTOMER = "Customer";

    /** A directly-referencing entity's simple name. */
    private static final String ORDER = "Order";

    /** An entity referencing the referencing entity. */
    private static final String SHIPMENT = "Shipment";

    /** The email field name. */
    private static final String EMAIL = "email";

    /** The delivery-address field name. */
    private static final String ADDRESS = "deliveryAddress";

    /** The field by which an order references its customer. */
    private static final String CUSTOMER_FIELD = "customer";

    /** The token entity's simple name. */
    private static final String REFRESH_TOKEN = "RefreshToken";

    /** The token's subject-identifier field. */
    private static final String ACCOUNT_ID = "accountId";

    /** The field by which a shipment references its order. */
    private static final String ORDER_FIELD = "order";

    /** A non-participating entity's simple name. */
    private static final String PRODUCT = "Product";

    /** An entity holding personal data but no path to the subject. */
    private static final String NEWSLETTER = "Newsletter";

    /** The field by which a household holds its members. */
    private static final String MEMBERS = "members";

    @Test
    void shouldReturnEmptyGraphWhenNoEntityDeclaresPersonalData() {

        final SourceType product = PrivacyFakes.record(PRODUCT, PrivacyFakes.plain("sku"));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(product), mock(SourceEnvironment.class));

        assertThat(graph.hasSubject()).isFalse();
        assertThat(graph.references()).isEmpty();
        assertThat(graph.unresolved()).isEmpty();
    }

    @Test
    void shouldFindSubjectWithNoReferrersWhenItStandsAlone() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer), mock(SourceEnvironment.class));

        assertThat(graph.hasSubject()).isTrue();
        assertThat(graph.subjectName()).isEqualTo(CUSTOMER);
        assertThat(graph.references()).isEmpty();
        assertThat(graph.unresolved()).isEmpty();
    }

    @Test
    void shouldReachEntityReferencingTheSubjectDirectly() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType order = PrivacyFakes.record(ORDER, PrivacyFakes.reference(CUSTOMER_FIELD, customer),
            PrivacyFakes.personal(ADDRESS));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer, order), mock(SourceEnvironment.class));

        assertThat(graph.references()).singleElement().satisfies(reference -> {

            assertThat(reference.ownerName()).isEqualTo(ORDER);
            assertThat(reference.fieldName()).isEqualTo(CUSTOMER_FIELD);
            assertThat(reference.depth()).isEqualTo(1);
        });
        assertThat(graph.unresolved()).isEmpty();
    }

    @Test
    void shouldReachEntityHoldingOnlyTheSubjectsIdentifierWhenItMarksSubjectIdField() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType token = PrivacyFakes.record(REFRESH_TOKEN, PrivacyFakes.subjectId(ACCOUNT_ID),
            PrivacyFakes.personal("deviceName"));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer, token), mock(SourceEnvironment.class));

        assertThat(graph.unresolved()).isEmpty();
        assertThat(graph.references()).singleElement().satisfies(reference -> {

            assertThat(reference.ownerName()).isEqualTo(REFRESH_TOKEN);
            assertThat(reference.fieldName()).isEqualTo(ACCOUNT_ID);
            assertThat(reference.depth()).isEqualTo(1);
            assertThat(reference.byKey()).isTrue();
        });
    }

    @Test
    void shouldMarkRelationshipReferenceAsNotByKey() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType order = PrivacyFakes.record(ORDER, PrivacyFakes.reference(CUSTOMER_FIELD, customer),
            PrivacyFakes.personal(ADDRESS));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer, order), mock(SourceEnvironment.class));

        assertThat(graph.references()).singleElement().satisfies(reference -> assertThat(reference.byKey()).isFalse());
    }

    @Test
    void shouldPreferTheSubjectIdFieldWhenTheEntityAlsoReferencesTheSubject() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType session = PrivacyFakes.record("Session", PrivacyFakes.reference(CUSTOMER_FIELD, customer),
            PrivacyFakes.subjectId(ACCOUNT_ID), PrivacyFakes.personal("agent"));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer, session), mock(SourceEnvironment.class));

        assertThat(graph.references()).singleElement().satisfies(reference -> {

            assertThat(reference.fieldName()).isEqualTo(ACCOUNT_ID);
            assertThat(reference.byKey()).isTrue();
        });
    }

    @Test
    void shouldNotTreatSubjectIdFieldAsPathToEntityOtherThanTheSubject() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType order = PrivacyFakes.record(ORDER, PrivacyFakes.reference(CUSTOMER_FIELD, customer),
            PrivacyFakes.personal(ADDRESS));
        final SourceType shipment = PrivacyFakes.record(SHIPMENT, PrivacyFakes.reference(ORDER_FIELD, order),
            PrivacyFakes.subjectId(ACCOUNT_ID), PrivacyFakes.personal("carrier"));

        final SubjectGraph graph
            = SubjectGraphScanner.scan(List.of(customer, order, shipment), mock(SourceEnvironment.class));

        // The key leads to the subject, so the shipment sits one hop away by its key rather than two by its order.
        assertThat(graph.references()).filteredOn(reference -> SHIPMENT.equals(reference.ownerName()))
            .singleElement()
            .satisfies(reference -> {

                assertThat(reference.depth()).isEqualTo(1);
                assertThat(reference.byKey()).isTrue();
            });
    }

    @Test
    void shouldReachEntityThroughCollectionReference() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType household = PrivacyFakes.record("Household", PrivacyFakes.collection(MEMBERS, customer),
            PrivacyFakes.personal("addressLine"));

        final SubjectGraph graph
            = SubjectGraphScanner.scan(List.of(customer, household), mock(SourceEnvironment.class));

        assertThat(graph.references()).singleElement()
            .satisfies(reference -> assertThat(reference.fieldName()).isEqualTo(MEMBERS));
    }

    @Test
    void shouldReachTransitivelyReferencingEntityAtIncreasingDepth() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType order = PrivacyFakes.record(ORDER, PrivacyFakes.reference(CUSTOMER_FIELD, customer),
            PrivacyFakes.personal(ADDRESS));
        final SourceType shipment = PrivacyFakes.record(SHIPMENT, PrivacyFakes.reference(ORDER_FIELD, order),
            PrivacyFakes.personal("recipientName"));

        final SubjectGraph graph
            = SubjectGraphScanner.scan(List.of(customer, order, shipment), mock(SourceEnvironment.class));

        assertThat(graph.references()).hasSize(2)
            .extracting(SubjectReference::ownerName, SubjectReference::depth)
            .containsExactly(Tuple.tuple(ORDER, 1), Tuple.tuple(SHIPMENT, 2));
    }

    @Test
    void shouldReportPersonalDataEntityThatCannotReachTheSubject() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType orphan = PrivacyFakes.record(NEWSLETTER, PrivacyFakes.personal("subscriberEmail"));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer, orphan), mock(SourceEnvironment.class));

        assertThat(graph.unresolved()).singleElement().satisfies(unresolved -> {

            assertThat(unresolved.ownerName()).isEqualTo(NEWSLETTER);
            assertThat(unresolved.reason()).contains("leave them in place");
        });
    }

    @Test
    void shouldNotDropReferenceMerelyBecauseTheEntityIsAlsoReachableAnotherWay() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType order = PrivacyFakes.record(ORDER, PrivacyFakes.reference(CUSTOMER_FIELD, customer),
            PrivacyFakes.personal(ADDRESS));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(order, customer), mock(SourceEnvironment.class));

        assertThat(graph.references()).hasSize(1);
        assertThat(graph.unresolved()).isEmpty();
    }

    @Test
    void shouldErrorWhenSecondSubjectIsDeclared() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType patient = PrivacyFakes.subject("Patient", PrivacyFakes.personal("mrn"));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer, patient), environment);

        then(environment).should().error(contains("second entity is annotated"), any(SourceElement.class));
        assertThat(graph.subjectName()).isEqualTo(CUSTOMER);
    }

    @Test
    void shouldErrorWhenPersonalDataIsDeclaredWithoutAnySubject() {

        final SourceType order = PrivacyFakes.record(ORDER, PrivacyFakes.personal(ADDRESS));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(order), environment);

        then(environment).should().error(contains("no entity is annotated"), any(SourceElement.class));
        assertThat(graph.hasSubject()).isFalse();
    }

    @Test
    void shouldNotErrorWhenApplicationUsesNoPrivacyAnnotationsAtAll() {

        final SourceType product = PrivacyFakes.record(PRODUCT, PrivacyFakes.plain("sku"));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        SubjectGraphScanner.scan(List.of(product), environment);

        then(environment).should(never()).error(any(), any());
    }

    @Test
    void shouldGroupReferencesByOwningEntity() {

        final SourceType customer = PrivacyFakes.subject(CUSTOMER, PrivacyFakes.personal(EMAIL));
        final SourceType order = PrivacyFakes.record(ORDER, PrivacyFakes.reference(CUSTOMER_FIELD, customer),
            PrivacyFakes.personal(ADDRESS));

        final SubjectGraph graph = SubjectGraphScanner.scan(List.of(customer, order), mock(SourceEnvironment.class));

        assertThat(graph.referencesByOwner()).containsOnlyKeys(order);
    }
}
