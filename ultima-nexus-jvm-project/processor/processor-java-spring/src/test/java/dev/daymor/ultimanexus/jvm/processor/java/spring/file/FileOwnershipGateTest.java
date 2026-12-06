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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Tests that every route of a blocking attachment controller of an {@code @OwnedBy} or {@code @TenantScoped} entity
 * reads the row through the entity's own service before it does anything, the reads in the caller's read scope and
 * the writes in the owner-only one for an owned entity, both in the caller's tenant for a tenant-scoped one, and that
 * an entity with neither keeps its controller exactly as it was.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileOwnershipGateTest {

    /** The uploaded artwork attachment. */
    private static final String ARTWORK = "TrackArtwork";

    /** The artwork's segment. */
    private static final String ARTWORK_SEGMENT = "artwork";

    /** The artwork's bucket. */
    private static final String ARTWORK_BUCKET = "track_artwork";

    /** The upload route. */
    private static final String UPLOAD = "upload";

    /** The removal route. */
    private static final String DELETE = "delete";

    /** The listing route. */
    private static final String LIST = "list";

    /** The download route. */
    private static final String DOWNLOAD = "download";

    /** The current-file route. */
    private static final String CURRENT = "current";

    /** The read check every GET route opens with. */
    private static final String READ_CHECK = "requireReadable(id);\n";

    /** The write check every other route opens with. */
    private static final String WRITE_CHECK = "requireWritable(id);\n";

    /** The service field the checks read through. */
    private static final String SERVICE = "TrackService entityService";

    /** The field declaration of the service. */
    private static final String SERVICE_FIELD = "private final " + SERVICE + ";";

    /** The read check reading the row through the service. */
    private static final String READ_THROUGH_SERVICE
        = "private void requireReadable(final UUID id) {\n        entityService.findById(id);";

    /** The owner-only transition scope a write of an owned row enters. */
    private static final String SCOPES = "TransitionScopes";

    /** The derived renditions' stem. */
    private static final String RENDITION = "TrackArtworkRendition";

    /** The renditions' segment. */
    private static final String RENDITION_SEGMENT = "artwork-rendition";

    /** The renditions' bucket. */
    private static final String RENDITION_BUCKET = "track_artwork_rendition";

    /** The background backdrop's segment. */
    private static final String BACKDROP_SEGMENT = "cover-backdrop";

    /** The backdrop's bucket. */
    private static final String BACKDROP_BUCKET = "track_cover_backdrop";

    @Test
    void shouldOpenEveryReadOfAnOwnedAttachmentWithTheReadCheck() {

        final Map<String, MethodSpec> routes = routesOf(ownedArtwork());

        assertThat(routes).containsOnlyKeys(UPLOAD, DELETE, LIST, DOWNLOAD, CURRENT);
        assertThat(List.of(LIST, DOWNLOAD, CURRENT))
            .allSatisfy(read -> assertThat(routes.get(read).code.toString()).as(read).startsWith(READ_CHECK));
    }

    @Test
    void shouldOpenEveryWriteOfAnOwnedAttachmentWithTheWriteCheck() {

        final Map<String, MethodSpec> routes = routesOf(ownedArtwork());

        assertThat(List.of(UPLOAD, DELETE))
            .allSatisfy(write -> assertThat(routes.get(write).code.toString()).as(write).startsWith(WRITE_CHECK));
    }

    // The check precedes the declared limits too, so a stranger learns nothing from a 413 or a 415 either.
    @Test
    void shouldCheckTheRowBeforeTheUploadIsLimitedStoredOrRemoved() {

        final Map<String, MethodSpec> routes = routesOf(ownedArtwork());

        assertThat(routes.get(UPLOAD).code.toString().indexOf(WRITE_CHECK)).isZero();
        assertThat(routes.get(UPLOAD).code.toString()).contains("attachments.attach(id, upload)");
        assertThat(routes.get(DELETE).code.toString()).contains("attachments.detach(id, fileId)");
    }

    @Test
    void shouldReadTheRowThroughTheEntityServiceNarrowedToTheCaller() {

        final String source = generate(ownedArtwork());

        assertThat(source).contains(SERVICE_FIELD)
            .contains("final " + SERVICE)
            .contains(READ_THROUGH_SERVICE)
            .contains("private void requireWritable(final UUID id) {\n"
                + "        TransitionScopes.call(TransitionScopes.Party.OWNER, () -> entityService.findById(id));");
    }

    @Test
    void shouldOpenEveryRouteOfTenantScopedAttachmentWithTheCheckItsMappingCallsFor() {

        final Map<String, MethodSpec> routes = routesOf(tenantArtwork());

        assertThat(routes).containsOnlyKeys(UPLOAD, DELETE, LIST, DOWNLOAD, CURRENT);
        assertThat(List.of(LIST, DOWNLOAD, CURRENT))
            .allSatisfy(read -> assertThat(routes.get(read).code.toString()).as(read).startsWith(READ_CHECK));
        assertThat(List.of(UPLOAD, DELETE))
            .allSatisfy(write -> assertThat(routes.get(write).code.toString()).as(write).startsWith(WRITE_CHECK));
    }

    // The service confines the by-id read to the caller's tenant; with no owner there is no narrower write scope, so
    // a write reads the row exactly as a read does and never enters the owner-only transition scope.
    @Test
    void shouldReadTheRowOfTenantScopedEntityThroughItsTenantConfinedService() {

        final String source = generate(tenantArtwork());

        assertThat(source).contains(SERVICE_FIELD)
            .contains(READ_THROUGH_SERVICE)
            .contains("private void requireWritable(final UUID id) {\n        entityService.findById(id);")
            .doesNotContain(SCOPES);
    }

    @Test
    void shouldScopeTheDerivedAndBackgroundRoutesOfTenantScopedEntity() {

        final Map<String,
            MethodSpec> variants = routesOf(new FileSubResourceControllerGenerator(
                FileGeneratorFixtures.tenantConfig(RENDITION, RENDITION_SEGMENT, RENDITION_BUCKET),
                FileGeneratorFixtures.rendition()));
        final Map<String,
            MethodSpec> derivation = routesOf(new FileSubResourceControllerGenerator(FileGeneratorFixtures
                .tenantConfig(FileGeneratorFixtures.BACKDROP_STEM, BACKDROP_SEGMENT, BACKDROP_BUCKET),
                FileGeneratorFixtures.backdrop()));

        assertThat(variants.values()).allSatisfy(route -> assertThat(route.code.toString()).startsWith(READ_CHECK));
        assertThat(derivation.get(DerivationStatusEndpoint.METHOD).code.toString()).startsWith(READ_CHECK);
    }

    @Test
    void shouldScopeTheVariantsOfAnOwnedDerivedAttachment() {

        final Map<String, MethodSpec> routes
            = routesOf(owned(RENDITION, RENDITION_SEGMENT, RENDITION_BUCKET, FileGeneratorFixtures.rendition()));

        assertThat(routes).containsOnlyKeys(LIST, DOWNLOAD, "variant");
        assertThat(routes.values()).allSatisfy(route -> assertThat(route.code.toString()).startsWith(READ_CHECK));
    }

    @Test
    void shouldScopeTheDerivationStatusOfAnOwnedBackgroundDerivation() {

        final Map<String, MethodSpec> routes = routesOf(owned(FileGeneratorFixtures.BACKDROP_STEM, BACKDROP_SEGMENT,
            BACKDROP_BUCKET, FileGeneratorFixtures.backdrop()));

        assertThat(routes.get(DerivationStatusEndpoint.METHOD).code.toString()).startsWith(READ_CHECK);
    }

    @Test
    void shouldLeaveTheControllerOfAnUnownedEntityAsItWas() {

        final String source = generate(new FileSubResourceControllerGenerator(
            FileGeneratorFixtures.config(ARTWORK, ARTWORK_SEGMENT, ARTWORK_BUCKET), FileGeneratorFixtures.artwork()));

        assertThat(source).doesNotContain("entityService")
            .doesNotContain("requireReadable")
            .doesNotContain("requireWritable")
            .doesNotContain(SCOPES);
    }

    @Test
    void shouldRefuseToGenerateRouteThatNamesNoRow() {

        final TypeSpec.Builder controller = TypeSpec.classBuilder("Strays")
            .addMethod(MethodSpec.methodBuilder("all")
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(SpringFileClassNames.GET_MAPPING)
                .build());
        final FileOwnershipGate gate
            = new FileOwnershipGate(FileGeneratorFixtures.ownedConfig(ARTWORK, ARTWORK_SEGMENT, ARTWORK_BUCKET).rows());

        assertThatIllegalStateException().isThrownBy(() -> gate.scopeRoutes(controller)).withMessageContaining("all");
    }

    // A mapping the gate does not know is held to the stricter check rather than let through as a read.
    @Test
    void shouldTreatEveryMappingButGetAsWrite() {

        final MethodSpec put = MethodSpec.methodBuilder("replace")
            .addAnnotation(SpringFileClassNames.GET_MAPPING.peerClass("PutMapping"))
            .build();

        assertThat(FileOwnershipGate.isRoute(put)).isTrue();
        assertThat(FileOwnershipGate.reads(put)).isFalse();
    }

    private static FileSubResourceControllerGenerator ownedArtwork() {

        return owned(ARTWORK, ARTWORK_SEGMENT, ARTWORK_BUCKET, FileGeneratorFixtures.artwork());
    }

    private static FileSubResourceControllerGenerator tenantArtwork() {

        return new FileSubResourceControllerGenerator(
            FileGeneratorFixtures.tenantConfig(ARTWORK, ARTWORK_SEGMENT, ARTWORK_BUCKET),
            FileGeneratorFixtures.artwork());
    }

    private static FileSubResourceControllerGenerator owned(
        final String stem, final String segment, final String bucket, final AttachmentShape shape) {

        return new FileSubResourceControllerGenerator(FileGeneratorFixtures.ownedConfig(stem, segment, bucket), shape);
    }

    private static Map<String, MethodSpec> routesOf(final FileSubResourceControllerGenerator generator) {

        return generator.generate().typeSpec.methodSpecs.stream()
            .filter(FileOwnershipGate::isRoute)
            .collect(Collectors.toMap(method -> method.name, Function.identity()));
    }

    private static String generate(final FileSubResourceControllerGenerator generator) {

        return generator.generate().toString();
    }
}
