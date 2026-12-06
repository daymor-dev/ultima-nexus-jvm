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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AttachmentShapePrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AttachmentShapePreconditionTest {

    /** The qualified name of the annotation under test. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The container the language generates when the annotation is repeated. */
    private static final String STORE_FILES_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFiles";

    /** The {@code name} attribute. */
    private static final String NAME = "name";

    /** The {@code maxSize} attribute. */
    private static final String MAX_SIZE = "maxSize";

    /** The {@code single} attribute. */
    private static final String SINGLE = "single";

    /** The uploaded source attachment. */
    private static final String ARTWORK = "artwork";

    /** The {@code derivation} attribute. */
    private static final String DERIVATION = "derivation";

    /** The {@code derivedFrom} attribute. */
    private static final String DERIVED_FROM = "derivedFrom";

    /** The derivation bean the renditions name. */
    private static final String RENDITIONS = "com.example.ArtworkRenditions";

    /** The {@code dedupe} attribute. */
    private static final String DEDUPE = "dedupe";

    /** The policy storing identical content once. */
    private static final String CHECKSUM = "CHECKSUM";

    /** A size limit. */
    private static final String FIVE_MEGABYTES = "5MB";

    @Test
    void shouldAcceptSingleBoundedSourcesWithNamedDerivations() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = AttachmentShapePrecondition.check(
            track(source().with(MAX_SIZE, FIVE_MEGABYTES), rendition().with(DERIVATION, RENDITIONS)), environment);

        assertThat(List.of(ok, environment.recorded().errors().isEmpty())).containsOnly(true);
    }

    @Test
    void shouldRejectDerivedAttachmentsWithoutDerivation() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        AttachmentShapePrecondition.check(track(source().with(MAX_SIZE, FIVE_MEGABYTES), rendition()), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains("names no derivation");
    }

    @Test
    void shouldRejectSourcesHoldingAnyNumberOfFiles() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        AttachmentShapePrecondition
            .check(track(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, ARTWORK).with(MAX_SIZE, FIVE_MEGABYTES),
                rendition().with(DERIVATION, RENDITIONS)), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains("single = true");
    }

    @Test
    void shouldRejectSourcesReadWholeWithoutSizeLimit() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        AttachmentShapePrecondition.check(track(source(), rendition().with(DERIVATION, RENDITIONS)), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains(MAX_SIZE);
    }

    @Test
    void shouldRejectDerivationsFromUndeclaredAttachments() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        AttachmentShapePrecondition.check(track(FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(NAME, "cover")
            .with(DERIVED_FROM, "missing")
            .with(DERIVATION, RENDITIONS)), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains("not an uploaded attachment");
    }

    @Test
    void shouldRejectUploadRulesOnDerivedAttachments() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        AttachmentShapePrecondition.check(track(source().with(MAX_SIZE, FIVE_MEGABYTES),
            rendition().with(DERIVATION, RENDITIONS).with(MAX_SIZE, FIVE_MEGABYTES)), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains("nothing uploads to it");
    }

    @Test
    void shouldRejectDedupeOnDerivedAttachments() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        AttachmentShapePrecondition.check(track(source().with(MAX_SIZE, FIVE_MEGABYTES),
            rendition().with(DERIVATION, RENDITIONS).with(DEDUPE, CHECKSUM)), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains(DEDUPE);
    }

    @Test
    void shouldAcceptDedupeOnUploadedAttachments() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = AttachmentShapePrecondition.check(track(source().with(MAX_SIZE, FIVE_MEGABYTES).with(DEDUPE, CHECKSUM),
                rendition().with(DERIVATION, RENDITIONS)), environment);

        assertThat(ok).isTrue();
    }

    private static FakeSourceAnnotation source() {

        return FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, ARTWORK).with(SINGLE, true);
    }

    private static FakeSourceAnnotation rendition() {

        return FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, "artworkRendition").with(DERIVED_FROM, ARTWORK);
    }

    private static FakeSourceType track(final FakeSourceAnnotation... declarations) {

        return FakeSourceType.of("com.example.Track", SourceShape.RECORD, List.of("id"), List.of())
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN).with("value", List.of(declarations)));
    }
}
