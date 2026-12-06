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

import javax.lang.model.element.TypeElement;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link SourcePersonalDataConfigReader}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// PMD reads the mocked diagnostic error(..) verifications below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
class SourcePersonalDataConfigReaderTest {

    /** The email field name. */
    private static final String EMAIL = "email";

    /** The display-name field name. */
    private static final String FULL_NAME = "fullName";

    /** A non-personal field name. */
    private static final String COUNTRY = "country";

    /** The subject entity's simple name. */
    private static final String CUSTOMER = "Customer";

    /** The order entity's simple name. */
    private static final String ORDER = "Order";

    /** The order's personal field. */
    private static final String DELIVERY_ADDRESS = "deliveryAddress";

    /** The role the subject entity admits. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** The token entity's simple name. */
    private static final String REFRESH_TOKEN = "RefreshToken";

    /** The token's subject-identifier field. */
    private static final String ACCOUNT_ID = "accountId";

    /** The token's personal field. */
    private static final String DEVICE_NAME = "deviceName";

    /** A non-participating entity's simple name. */
    private static final String PRODUCT = "Product";

    /** The anonymized replacement literal under test. */
    private static final String ERASED = "[erased]";

    @Test
    void shouldReturnDisabledWhenNoAnnotationPresent() {

        final TypeElement type = PrivacyElementMocks.recordType(PRODUCT, PrivacyElementMocks.plainComponent("sku"));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.subject()).isFalse();
        assertThat(config.fields()).isEmpty();
        assertThat(config.participates()).isFalse();
    }

    @Test
    void shouldReadSubjectFlagAndFieldsWhenBothPresent() {

        final TypeElement type
            = PrivacyElementMocks.subjectRecord(CUSTOMER, PrivacyElementMocks.personalComponent(EMAIL),
                PrivacyElementMocks.personalComponent(FULL_NAME), PrivacyElementMocks.plainComponent(COUNTRY));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.subject()).isTrue();
        assertThat(config.fields()).extracting(PersonalFieldConfig::name).containsExactly(EMAIL, FULL_NAME);
    }

    @Test
    void shouldTreatEntityWithPersonalFieldsButNoSubjectFlagAsParticipating() {

        final TypeElement type
            = PrivacyElementMocks.recordType(ORDER, PrivacyElementMocks.personalComponent(DELIVERY_ADDRESS));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.subject()).isFalse();
        assertThat(config.participates()).isTrue();
    }

    @Test
    void shouldDefaultToClearingTheFieldWhenNoReplacementDeclared() {

        final TypeElement type = PrivacyElementMocks.recordType(CUSTOMER, PrivacyElementMocks.personalComponent(EMAIL));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.fields()).singleElement().satisfies(field -> assertThat(field.clearsToNull()).isTrue());
    }

    @Test
    void shouldReadAnonymizedReplacementWhenDeclared() {

        final TypeElement type
            = PrivacyElementMocks.recordType(CUSTOMER, PrivacyElementMocks.personalComponent(FULL_NAME, ERASED, false));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.fields()).singleElement().satisfies(field -> {

            assertThat(field.anonymizedAs()).isEqualTo(ERASED);
            assertThat(field.clearsToNull()).isFalse();
        });
    }

    @Test
    void shouldReportEncryptedFieldsWhenAnyIsCryptoShreddable() {

        final TypeElement type = PrivacyElementMocks.recordType(CUSTOMER,
            PrivacyElementMocks.personalComponent(EMAIL, "", true), PrivacyElementMocks.personalComponent(FULL_NAME));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.hasEncryptedFields()).isTrue();
        assertThat(config.fields()).extracting(PersonalFieldConfig::encrypted).containsExactly(true, false);
    }

    @Test
    void shouldPreserveDeclarationOrderOfPersonalFields() {

        final TypeElement type = PrivacyElementMocks.recordType(CUSTOMER, PrivacyElementMocks.personalComponent("c"),
            PrivacyElementMocks.personalComponent("a"), PrivacyElementMocks.personalComponent("b"));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.fields()).extracting(PersonalFieldConfig::name).containsExactly("c", "a", "b");
    }

    @Test
    void shouldWarnWhenSubjectDeclaresNoPersonalFields() {

        final TypeElement type = PrivacyElementMocks.subjectRecord(CUSTOMER, PrivacyElementMocks.plainComponent("id"));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        SourcePersonalDataConfigReader.read(new JavacSourceType(type), environment);

        then(environment).should().note(contains("declares no personal-data fields"), any(SourceElement.class));
    }

    @Test
    void shouldNotWarnWhenSubjectDeclaresPersonalFields() {

        final TypeElement type
            = PrivacyElementMocks.subjectRecord(CUSTOMER, PrivacyElementMocks.personalComponent(EMAIL));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        SourcePersonalDataConfigReader.read(new JavacSourceType(type), environment);

        then(environment).should(never()).note(any(), any());
    }

    @Test
    void shouldAdmitNoRoleBesidesTheSubjectWhenNoneAreDeclared() {

        final TypeElement type
            = PrivacyElementMocks.subjectRecord(CUSTOMER, PrivacyElementMocks.personalComponent(EMAIL));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.accessRoles()).isEmpty();
    }

    @Test
    void shouldReadTheRolesTheSubjectAdmitsWhenDeclared() {

        final TypeElement type = PrivacyAccessMocks.subjectRecordAdmitting(CUSTOMER, List.of(ADMIN_ROLE, "DPO"),
            PrivacyElementMocks.personalComponent(EMAIL));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.accessRoles()).containsExactly(ADMIN_ROLE, "DPO");
    }

    @Test
    void shouldRejectBlankAccessRoleSinceNoCallerCouldHoldIt() {

        final TypeElement type = PrivacyAccessMocks.subjectRecordAdmitting(CUSTOMER, List.of(" "),
            PrivacyElementMocks.personalComponent(EMAIL));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        SourcePersonalDataConfigReader.read(new JavacSourceType(type), environment);

        then(environment).should().error(contains("blank role"), any(SourceElement.class));
    }

    @Test
    void shouldReadTheSubjectIdFieldWhenOneIsMarked() {

        final TypeElement type = PrivacyElementMocks.recordType(REFRESH_TOKEN,
            PrivacyAccessMocks.subjectIdComponent(ACCOUNT_ID), PrivacyElementMocks.personalComponent(DEVICE_NAME));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.subjectIdField()).isEqualTo(ACCOUNT_ID);
    }

    @Test
    void shouldReadNoSubjectIdFieldWhenNoneIsMarked() {

        final TypeElement type
            = PrivacyElementMocks.recordType(ORDER, PrivacyElementMocks.personalComponent(DELIVERY_ADDRESS));

        final PersonalDataConfig config
            = SourcePersonalDataConfigReader.read(new JavacSourceType(type), mock(SourceEnvironment.class));

        assertThat(config.subjectIdField()).isNull();
    }

    @Test
    void shouldRejectMoreThanOneSubjectIdField() {

        final TypeElement type
            = PrivacyElementMocks.recordType(REFRESH_TOKEN, PrivacyAccessMocks.subjectIdComponent(ACCOUNT_ID),
                PrivacyAccessMocks.subjectIdComponent("ownerId"), PrivacyElementMocks.personalComponent(DEVICE_NAME));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        final PersonalDataConfig config = SourcePersonalDataConfigReader.read(new JavacSourceType(type), environment);

        then(environment).should().error(contains("more than one field @SubjectId"), any(SourceElement.class));
        assertThat(config.subjectIdField()).isNull();
    }

    @Test
    void shouldRejectSubjectIdFieldOnEntityWithNoPersonalField() {

        final TypeElement type
            = PrivacyElementMocks.recordType(REFRESH_TOKEN, PrivacyAccessMocks.subjectIdComponent(ACCOUNT_ID));
        final SourceEnvironment environment = mock(SourceEnvironment.class);

        SourcePersonalDataConfigReader.read(new JavacSourceType(type), environment);

        then(environment).should().error(contains("declares no @PersonalData field"), any(SourceElement.class));
    }

    @Test
    void shouldResolveFieldsOnPlainClassAsWellAsRecord() {

        final TypeElement type = PrivacyElementMocks.classType(CUSTOMER, PrivacyElementMocks.personalField(EMAIL));

        final List<PersonalFieldConfig> fields = SourcePersonalDataConfigReader.readFields(new JavacSourceType(type));

        assertThat(fields).extracting(PersonalFieldConfig::name).containsExactly(EMAIL);
    }
}
