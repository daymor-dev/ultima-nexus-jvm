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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the functional tests {@link PageTestCollector} generates for a
 * {@code @GeneratePage} declaration carrying {@code @GenerateTests}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PageTestCollectorTest {

    /** The {@code @GeneratePage} annotation FQN. */
    private static final String PAGE_FQN = "dev.daymor.ultimanexus.jvm.annotation.GeneratePage";

    /** The {@code @GeneratePage.ContentBlock} annotation FQN. */
    private static final String BLOCK_FQN = PAGE_FQN + ".ContentBlock";

    /** The processor name stamped on generated classes. */
    private static final String PROCESSOR = "processor";

    /** The declared page title. */
    private static final String TITLE = "Welcome";

    /** The declared paragraph text. */
    private static final String PARAGRAPH = "A page declared by annotation.";

    /** The declared texts as the generated code lists them, quoted and comma-separated. */
    private static final String TEXT_ARGUMENTS = "\"" + TITLE + "\", \"" + PARAGRAPH + "\"";

    /** The {@code backends} attribute name. */
    private static final String BACKENDS = "backends";

    /** The generated htmx page test simple name. */
    private static final String HTMX_TEST = "LandingPageFrontendFT";

    /** The generated Vaadin page render test simple name. */
    private static final String RENDER_TEST = "LandingPageFrontendRenderFT";

    /** A persisted entity declared alongside the page. */
    private static final String PORTAL = "com.example.Portal";

    /** The Postgres container configuration class literal. */
    private static final String POSTGRES_CONFIG = "PostgresContainerTestConfig.class";

    @Test
    void shouldGenerateVaadinAndHtmxTestsWhenPageTargetsBothBackends() {

        final List<JavaFile> files = collect(page(pageAnnotation()), List.of());

        assertThat(files).extracting(file -> file.typeSpec.name).containsExactly(RENDER_TEST, HTMX_TEST);
    }

    @Test
    void shouldGenerateOnlyHtmxTestWhenPageTargetsOnlyHtmx() {

        final List<JavaFile> files = collect(page(pageAnnotation().with(BACKENDS, List.of("htmx"))), List.of());

        assertThat(files).extracting(file -> file.typeSpec.name).containsExactly(HTMX_TEST);
    }

    @Test
    void shouldAssertDeclaredRouteTitleAndTextsWhenHtmxPageTested() {

        final String htmx = source(collect(page(pageAnnotation()), List.of()), HTMX_TEST);

        assertThat(htmx).contains("implements FTPageHtmxTest")
            .contains("return \"/ui/welcome\"")
            .contains("return \"" + TITLE + "\"")
            .contains("List.of(" + TEXT_ARGUMENTS + ")")
            .contains("return 0")
            .doesNotContain("raw markup");
    }

    @Test
    void shouldTestWithoutDatabaseWhenApplicationKeepsNoStore() {

        final List<JavaFile> files = collect(page(pageAnnotation()), List.of());

        assertThat(files).extracting(JavaFile::toString).noneMatch(source -> source.contains(POSTGRES_CONFIG));
    }

    @Test
    void shouldProvideDatabaseWhenApplicationDeclaresStack() {

        final SourceType stack = FakeSourceType.of(PORTAL, SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.GenerateStack"));

        final List<JavaFile> files = collect(page(pageAnnotation()), List.of(stack));

        assertThat(files).extracting(JavaFile::toString).allMatch(source -> source.contains(POSTGRES_CONFIG));
    }

    @Test
    void shouldExpectOneSectionPerEmbeddedEntityWhenPageIsDashboard() {

        final FakeSourceAnnotation dashboard = pageAnnotation().with("entities", List.of(PORTAL, "com.example.Ticket"));

        final String htmx = source(collect(page(dashboard), List.of()), HTMX_TEST);

        assertThat(htmx).contains("return 2").contains(POSTGRES_CONFIG);
    }

    @Test
    void shouldAssertRecordedTitleAndRenderedTextsWhenVaadinPageTested() {

        final String render = source(collect(page(pageAnnotation()), List.of()), RENDER_TEST);

        assertThat(render).contains("extends SpringBrowserlessTest")
            .contains("navigate(LandingPageView.class)")
            .contains("UI.getCurrent().getInternals().getTitle()).isEqualTo(\"" + TITLE + "\")")
            .contains("getTextRecursively()).contains(" + TEXT_ARGUMENTS + ")");
    }

    @Test
    void shouldGenerateNothingWhenDeclarationIsNotPage() {

        final SourceType entity = FakeSourceType.of("com.example.Note", SourceShape.RECORD, List.of(), List.of());

        assertThat(collect(entity, List.of())).isEmpty();
    }

    private static List<JavaFile> collect(final SourceType pageType, final List<SourceType> roundTypes) {

        return PageTestCollector.collect(pageType, GenerateTestsConfig.defaults(), PROCESSOR, roundTypes,
            TenantResolverOption.HEADER);
    }

    private static SourceType page(final FakeSourceAnnotation annotation) {

        return FakeSourceType.of("com.example.LandingPage", SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(annotation);
    }

    private static FakeSourceAnnotation pageAnnotation() {

        return FakeSourceAnnotation.of(PAGE_FQN)
            .with("route", "welcome")
            .with("title", TITLE)
            .with("content",
                List.of(block("HEADING", TITLE), block("PARAGRAPH", PARAGRAPH), block("HTML", "<p>raw markup</p>")));
    }

    private static FakeSourceAnnotation block(final String kind, final String text) {

        return FakeSourceAnnotation.of(BLOCK_FQN).with("kind", kind).with("text", text);
    }

    private static String source(final List<JavaFile> files, final String simpleName) {

        return files.stream()
            .filter(file -> simpleName.equals(file.typeSpec.name))
            .map(JavaFile::toString)
            .findFirst()
            .orElse("");
    }
}
