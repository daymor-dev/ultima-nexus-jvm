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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral DTO configuration reader, covering mode resolution,
 * user-supplied mapper precedence, and naming overrides.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceDtoConfigReaderTest {

    /** The annotation enabling DTO generation. */
    private static final String GENERATE_DTO_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** The annotation overriding generated names. */
    private static final String DTO_NAMING_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoNaming";

    /** The type under test. */
    private static final String VOUCHER_FQN = "com.example.Voucher";

    /** The mode attribute. */
    private static final String MODE_ATTR = "mode";

    /** A user-supplied combined mapper. */
    private static final String COMBINED_MAPPER = "com.example.VoucherMapper";

    /** A user-supplied one-way mapper. */
    private static final String DTO_MAPPER = "com.example.VoucherDtoMapper";

    /** The suffix-override attribute. */
    private static final String DTO_SUFFIX_ATTR = "dtoSuffix";

    /** The suffix override asserted by the naming tests. */
    private static final String PAYLOAD_SUFFIX = "Payload";

    /** A group every write is validated against. */
    private static final String DRAFT_CHECKS = "com.example.DraftChecks";

    /** A group only a create is validated against. */
    private static final String ON_CREATE = "com.example.OnCreate";

    /** A group only a replacement is validated against. */
    private static final String ON_REPLACE = "com.example.OnReplace";

    private static FakeSourceType voucher() {

        return FakeSourceType.of(VOUCHER_FQN, SourceShape.RECORD, List.of(), List.of());
    }

    private static FakeSourceType withDto(final FakeSourceAnnotation generateDto) {

        return voucher().withAnnotation(generateDto);
    }

    @Test
    @DisplayName("Should report the default config when the DTO annotation is absent")
    void shouldReportDefaultConfigWhenAnnotationAbsent() {

        // Assert
        assertThat(SourceDtoConfigReader.read(voucher())).isSameAs(DtoConfig.DEFAULT);
    }

    @Test
    @DisplayName("Should report the default naming when the naming annotation is absent")
    void shouldReportDefaultNamingWhenAnnotationAbsent() {

        // Assert
        assertThat(SourceDtoConfigReader.readNaming(voucher())).isSameAs(DtoNamingConfig.DEFAULT);
    }

    @Test
    @DisplayName("Should read the written mode")
    void shouldReadWrittenMode() {

        // Arrange
        final FakeSourceType type
            = withDto(FakeSourceAnnotation.of(GENERATE_DTO_FQN).with(MODE_ATTR, DtoConfig.Mode.SINGLE.name()));

        // Assert
        assertThat(SourceDtoConfigReader.read(type).mode()).isEqualTo(DtoConfig.Mode.SINGLE);
    }

    @Test
    @DisplayName("Should default to the split mode when the annotation writes no mode")
    void shouldDefaultToSplitModeWhenModeUnwritten() {

        // Assert
        assertThat(SourceDtoConfigReader.read(withDto(FakeSourceAnnotation.of(GENERATE_DTO_FQN))).mode())
            .isEqualTo(DtoConfig.Mode.SPLIT);
    }

    @Test
    @DisplayName("Should read the validation groups of every write, of create and of replace separately")
    void shouldReadValidationGroupsPerOperation() {

        // Arrange
        final FakeSourceType type = withDto(FakeSourceAnnotation.of(GENERATE_DTO_FQN)
            .with("validationGroups", List.of(DRAFT_CHECKS))
            .with("createGroups", List.of(ON_CREATE))
            .with("replaceGroups", List.of(ON_REPLACE)));

        // Act
        final ValidationGroupsConfig groups = SourceDtoConfigReader.read(type).validationGroups();

        // Assert
        assertThat(groups)
            .isEqualTo(new ValidationGroupsConfig(List.of(DRAFT_CHECKS), List.of(ON_CREATE), List.of(ON_REPLACE)));
    }

    @Test
    @DisplayName("Should declare no validation group when the annotation lists none")
    void shouldDeclareNoValidationGroupWhenNoneListed() {

        // Assert
        assertThat(SourceDtoConfigReader.read(withDto(FakeSourceAnnotation.of(GENERATE_DTO_FQN))).validationGroups())
            .isEqualTo(ValidationGroupsConfig.NONE);
    }

    @Test
    @DisplayName("Should read a user-supplied combined mapper")
    void shouldReadUserSuppliedCombinedMapper() {

        // Arrange
        final FakeSourceType type = withDto(FakeSourceAnnotation.of(GENERATE_DTO_FQN).with("mapper", COMBINED_MAPPER));

        // Assert
        assertThat(SourceDtoConfigReader.read(type).userClasses().mapper()).isEqualTo(COMBINED_MAPPER);
    }

    @Test
    @DisplayName("Should read a one-way mapper independently of the combined mapper")
    void shouldReadOneWayMapperIndependently() {

        // Arrange
        final FakeSourceType type = withDto(FakeSourceAnnotation.of(GENERATE_DTO_FQN).with("dtoMapper", DTO_MAPPER));

        // Assert
        assertThat(SourceDtoConfigReader.read(type).userClasses().dtoMapper()).isEqualTo(DTO_MAPPER);
        assertThat(SourceDtoConfigReader.read(type).userClasses().mapper()).isEmpty();
    }

    @Test
    @DisplayName("Should override the declared suffix when the naming annotation writes one")
    void shouldOverrideSuffixWhenNamingWritesOne() {

        // Arrange
        final FakeSourceType type
            = voucher().withAnnotation(FakeSourceAnnotation.of(DTO_NAMING_FQN).with(DTO_SUFFIX_ATTR, PAYLOAD_SUFFIX));

        // Assert
        assertThat(SourceDtoConfigReader.readNaming(type).suffixes().dto()).isEqualTo(PAYLOAD_SUFFIX);
    }

    @Test
    @DisplayName("Should read both configurations independently when both annotations are present")
    void shouldReadBothConfigurationsIndependently() {

        // Arrange
        final FakeSourceType type = voucher()
            .withAnnotation(FakeSourceAnnotation.of(GENERATE_DTO_FQN).with(MODE_ATTR, DtoConfig.Mode.SINGLE.name()))
            .withAnnotation(FakeSourceAnnotation.of(DTO_NAMING_FQN).with(DTO_SUFFIX_ATTR, PAYLOAD_SUFFIX));

        // Assert
        assertThat(SourceDtoConfigReader.read(type).mode()).isEqualTo(DtoConfig.Mode.SINGLE);
        assertThat(SourceDtoConfigReader.readNaming(type).suffixes().dto()).isEqualTo(PAYLOAD_SUFFIX);
    }
}
