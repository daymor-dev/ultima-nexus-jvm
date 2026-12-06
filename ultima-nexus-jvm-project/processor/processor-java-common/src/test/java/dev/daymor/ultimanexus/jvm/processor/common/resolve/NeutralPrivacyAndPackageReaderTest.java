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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SourcePersonalDataConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the privacy, entity-package and alias readers over a
 * language-neutral declaration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralPrivacyAndPackageReaderTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The package the declaration lives in. */
    private static final String OWNER_PACKAGE = "com.example";

    /** The personal-data annotation's fully qualified name. */
    private static final String PERSONAL_DATA_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersonalData";

    /** The DTO-generation annotation's fully qualified name. */
    private static final String GENERATE_DTO_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** The DTO-naming annotation's fully qualified name. */
    private static final String DTO_NAMING_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoNaming";

    /** The alias-carrying annotation used by the alias cases. */
    private static final String ALIASED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Aliased";

    /** A representative personal-data property name. */
    private static final String EMAIL = "email";

    /** The string type used by the fake properties. */
    private static final String STRING_TYPE = "java.lang.String";

    /** The attribute marking a declaration as the data subject. */
    private static final String SUBJECT_ATTR = "subject";

    /** The unnamed attribute of an aliased pair. */
    private static final String VALUE_ATTR = "value";

    /** The named attribute of an aliased pair. */
    private static final String PATH_ATTR = "path";

    /** A representative aliased value. */
    private static final String PATH = "/vouchers";

    /** A differing aliased value, used to trigger the disagreement error. */
    private static final String OTHER_PATH = "/coupons";

    /** A representative anonymization replacement literal. */
    private static final String REDACTED = "redacted";

    /** A representative explicit entity-package override. */
    private static final String OVERRIDE_PACKAGE = "com.override";

    @Test
    void shouldResolveNoPersonalDataWhenAnnotationAbsent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(EMAIL), List.of());

        final PersonalDataConfig config = SourcePersonalDataConfigReader.read(type, environment);

        assertThat(config.subject()).isFalse();
        assertThat(config.fields()).isEmpty();
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldReadPersonalFieldsInDeclarationOrder() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceProperty personal = FakeSourceProperty.of(EMAIL, STRING_TYPE)
            .withAnnotation(
                FakeSourceAnnotation.of(PERSONAL_DATA_FQN).with("anonymizedAs", REDACTED).with("encrypted", true));
        final FakeSourceProperty plain = FakeSourceProperty.of("code", STRING_TYPE);
        final FakeSourceType type
            = FakeSourceType.withProperties(OWNER, SourceShape.RECORD, List.of(personal, plain), List.of())
                .withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA_FQN).with(SUBJECT_ATTR, true));

        final PersonalDataConfig config = SourcePersonalDataConfigReader.read(type, environment);

        assertThat(config.subject()).isTrue();
        assertThat(config.fields()).hasSize(1);
        assertThat(config.fields().getFirst().name()).isEqualTo(EMAIL);
        assertThat(config.fields().getFirst().anonymizedAs()).isEqualTo(REDACTED);
        assertThat(config.fields().getFirst().encrypted()).isTrue();
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldNoteWhenSubjectDeclaresNoPersonalFields() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(EMAIL), List.of())
            .withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA_FQN).with(SUBJECT_ATTR, true));

        final PersonalDataConfig config = SourcePersonalDataConfigReader.read(type, environment);

        assertThat(config.subject()).isTrue();
        assertThat(environment.recorded().notes()).hasSize(1);
        assertThat(environment.recorded().notes().getFirst()).contains("no personal-data fields");
    }

    @Test
    void shouldKeepDefaultPackageWhenDtoModeIsNotSingle() {

        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        final String resolved = SourceEntityPackageReader.read(type, "", OWNER_PACKAGE);

        assertThat(resolved).isEqualTo(OWNER_PACKAGE);
    }

    @Test
    void shouldPreferTheExplicitPackageOverride() {

        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        final String resolved = SourceEntityPackageReader.read(type, OVERRIDE_PACKAGE, OWNER_PACKAGE);

        assertThat(resolved).isEqualTo(OVERRIDE_PACKAGE);
    }

    @Test
    void shouldComposeEntitySubPackageWhenDtoModeIsSingle() {

        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(FakeSourceAnnotation.of(GENERATE_DTO_FQN).with("mode", "SINGLE"))
            .withAnnotation(FakeSourceAnnotation.of(DTO_NAMING_FQN).with("entityPackage", "entity"));

        final String resolved = SourceEntityPackageReader.read(type, "", OWNER_PACKAGE);

        assertThat(resolved).isEqualTo("com.example.entity");
    }

    @Test
    void shouldPreferTheNamedAliasOverValue() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation aliased
            = FakeSourceAnnotation.of(ALIASED_FQN).with(VALUE_ATTR, OTHER_PATH).with(PATH_ATTR, PATH);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        final String resolved = SourceAliasReader.readString(aliased, VALUE_ATTR, PATH_ATTR, "", environment, type);

        assertThat(resolved).isEqualTo(PATH);
        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains("aliases");
    }

    @Test
    void shouldFallBackToValueWhenOnlyValueIsWritten() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation aliased = FakeSourceAnnotation.of(ALIASED_FQN).with(VALUE_ATTR, PATH);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        final String resolved = SourceAliasReader.readString(aliased, VALUE_ATTR, PATH_ATTR, "", environment, type);

        assertThat(resolved).isEqualTo(PATH);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldStayQuietWhenBothAliasesAgree() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation aliased
            = FakeSourceAnnotation.of(ALIASED_FQN).with(VALUE_ATTR, PATH).with(PATH_ATTR, PATH);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        final String resolved = SourceAliasReader.readString(aliased, VALUE_ATTR, PATH_ATTR, "", environment, type);

        assertThat(resolved).isEqualTo(PATH);
        assertThat(environment.recorded().errors()).isEmpty();
    }
}
