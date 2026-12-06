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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the unrecognised-property report.
 *
 * <p>
 * The finding behind this class was silent data loss: a misspelled storage root sent a whole
 * media library to the system temp directory while every upload, download and test kept
 * passing. So the cases worth pinning hardest are the ones that decide whether a warning is
 * trusted — a real typo must be named <em>with</em> its correction, and a legitimate key must
 * never be reported, because a check that cries wolf is one nobody reads.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PropertyNamespaceReportTest {

    /** The key the finding's application meant to set. */
    private static final String BASE_PATH = "ultima-nexus.file.base-path";

    /** The key it actually set, which nothing bound. */
    private static final String MISSPELLED = "ultima-nexus.file.local.root";

    /** A representative known-key set. */
    private static final Set<String> KNOWN = Set.of(BASE_PATH, "ultima-nexus.security.filter-chain.jwt.signing-secret",
        "ultima-nexus.cache.ttl", "ultima-nexus.i18n.messages");

    @Test
    void shouldReportTheKeyNothingBinds() {

        final List<PropertyNamespaceReport.Unknown> unknown = PropertyNamespaceReport.of(List.of(MISSPELLED), KNOWN);

        assertThat(unknown).singleElement().extracting(PropertyNamespaceReport.Unknown::key).isEqualTo(MISSPELLED);
    }

    // The whole value of the warning is the correction. Reporting only "unknown key" leaves the
    // reader doing the search that the framework can do for them.
    @Test
    void shouldNameTheKeyTheTypoWasProbablyMeantToBe() {

        final List<PropertyNamespaceReport.Unknown> unknown
            = PropertyNamespaceReport.of(List.of("ultima-nexus.file.base-pth"), KNOWN);

        assertThat(unknown).singleElement()
            .extracting(PropertyNamespaceReport.Unknown::describe)
            .asString()
            .contains(BASE_PATH);
    }

    @Test
    void shouldAcceptTheKeyTheFrameworkDeclares() {

        assertThat(PropertyNamespaceReport.of(List.of(BASE_PATH), KNOWN)).isEmpty();
    }

    // A map-valued property is declared once and set under arbitrary sub-keys, and an indexed list
    // arrives as name[0]. Neither can be enumerated, so a declared key covers everything beneath it.
    @Test
    void shouldAcceptAnOpenEndedKeyBeneathItsDeclaredPrefix() {

        assertThat(PropertyNamespaceReport.of(List.of("ultima-nexus.i18n.messages.greeting"), KNOWN)).isEmpty();
        assertThat(PropertyNamespaceReport.of(List.of("ultima-nexus.i18n.messages[0]"), KNOWN)).isEmpty();
    }

    // An environment variable is the one place a typo on a command line arrives, and it is spelled
    // in a different case and separator than the metadata. Judging the raw spelling would report
    // every legitimate override as unknown.
    @Test
    void shouldAcceptTheKeySpelledAsAnEnvironmentVariable() {

        assertThat(PropertyNamespaceReport.of(List.of("ULTIMA_NEXUS_FILE_BASE_PATH"), KNOWN)).isEmpty();
        assertThat(PropertyNamespaceReport.of(List.of("ULTIMANEXUS_FILE_BASEPATH"), KNOWN)).isEmpty();
        assertThat(PropertyNamespaceReport.of(List.of("ULTIMA_NEXUS_I18N_MESSAGES_GREETING"), KNOWN)).isEmpty();
    }

    // Recognising the spelling is only half of it: an environment variable is where a typo passed on a
    // command line arrives, so a misspelled one must be reported, with the key it was meant to be.
    @Test
    void shouldReportMisspelledEnvironmentVariable() {

        final String misspelled = "ULTIMA_NEXUS_FILE_BASE_PTH";

        assertThat(PropertyNamespaceReport.inNamespace(misspelled)).isTrue();
        assertThat(PropertyNamespaceReport.of(List.of(misspelled), KNOWN)).singleElement()
            .extracting(PropertyNamespaceReport.Unknown::describe)
            .asString()
            .contains(BASE_PATH);
    }

    @Test
    void shouldIgnoreAnEnvironmentVariableOutsideTheNamespace() {

        assertThat(PropertyNamespaceReport.inNamespace("JAVA_HOME")).isFalse();
        assertThat(PropertyNamespaceReport.inNamespace("SPRING_DATASOURCE_URL")).isFalse();
    }

    @Test
    void shouldAcceptTheKeySpelledInCamelCase() {

        assertThat(PropertyNamespaceReport.of(List.of("ultima-nexus.file.basePath"), KNOWN)).isEmpty();
    }

    // The framework owns its own prefix and nothing else. Judging spring.* or a third party's keys
    // would fail startups over configuration this check knows nothing about.
    @Test
    void shouldIgnoreEveryKeyOutsideTheFrameworksOwnNamespace() {

        assertThat(PropertyNamespaceReport.of(List.of("spring.datasource.url", "logging.level.root"), KNOWN)).isEmpty();
    }

    // A key bearing no resemblance to anything declared gets no suggestion: an invented correction
    // is worse than none, because the reader acts on it.
    @Test
    void shouldOfferNoSuggestionWhenNothingIsClose() {

        final List<PropertyNamespaceReport.Unknown> unknown
            = PropertyNamespaceReport.of(List.of("ultima-nexus.completely.unrelated.setting"), KNOWN);

        assertThat(unknown).singleElement()
            .extracting(PropertyNamespaceReport.Unknown::suggestion)
            .satisfies(suggestion -> assertThat(suggestion).isEmpty());
    }

    @Test
    void shouldReportEveryUnknownKeyRatherThanTheFirst() {

        final List<PropertyNamespaceReport.Unknown> unknown
            = PropertyNamespaceReport.of(List.of(MISSPELLED, "ultima-nexus.cache.tt"), KNOWN);

        assertThat(unknown).hasSize(2);
    }
}
