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
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileOwnershipGate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that every route of a reactive attachment controller of an {@code @OwnedBy} entity waits for the row to be
 * read narrowed to the caller before it does its own work, the reads in the caller's read scope and the writes in
 * its writable narrowing, and that an entity without an owner keeps its controller exactly as it was.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFileOwnershipGateTest {

    /** The uploaded artwork attachment. */
    private static final String ARTWORK = "TrackArtwork";

    /** The artwork's segment. */
    private static final String SEGMENT = "artwork";

    /** The derived artwork rendition attachment. */
    private static final String RENDITION = "TrackArtworkRendition";

    /** The rendition's segment. */
    private static final String RENDITION_SEGMENT = "artworkRendition";

    /** The derived cover backdrop attachment. */
    private static final String BACKDROP = "TrackCoverBackdrop";

    /** The backdrop's segment. */
    private static final String BACKDROP_SEGMENT = "coverBackdrop";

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

    /** How every read route opens. */
    private static final String READ_CHECK = "return requireReadable(id)";

    @Test
    void shouldDeferTheUploadUntilTheCallerMayChangeTheRow() {

        final Map<String, MethodSpec> routes = routes(ReactiveFileFixtures.ownedConfig(ARTWORK, SEGMENT));

        assertThat(routes.get(UPLOAD).code.toString())
            .isEqualTo("return requireWritable(id).then(reactor.core.publisher.Mono.defer(() -> "
                + "uploadAuthorised(id, file)));\n");
        assertThat(routes.get(DELETE).code.toString()).startsWith("return requireWritable(id).then(");
    }

    @Test
    void shouldDeferEveryReadUntilTheCallerMayReadTheRow() {

        final Map<String, MethodSpec> routes = routes(ReactiveFileFixtures.ownedConfig(ARTWORK, SEGMENT));

        assertThat(routes).containsOnlyKeys(UPLOAD, DELETE, LIST, DOWNLOAD, CURRENT);
        assertThat(routes.get(LIST).code.toString()).startsWith(READ_CHECK + ".thenMany(");
        assertThat(List.of(DOWNLOAD, CURRENT))
            .allSatisfy(read -> assertThat(routes.get(read).code.toString()).startsWith(READ_CHECK + ".then("));
    }

    @Test
    void shouldReadTheRowThroughTheServiceInTheCallersScope() {

        final String source
            = source(ReactiveFileFixtures.ownedConfig(ARTWORK, SEGMENT), ReactiveFileFixtures.artwork());

        assertThat(source).contains("private final TrackService entityService;")
            .contains("this.ownershipPolicy = ownershipRegistry.policyFor(\"Track\").orElseThrow()")
            .contains("ownershipScopeResolver.scopeFor(ownershipPolicy)")
            .contains(".flatMap(scope -> ReactorFlow.toFlux(entityService.findById(scope, id)).next())")
            .contains(".flatMap(scope -> ReactorFlow.toFlux(entityService.findById(scope.writable(), id)).next())")
            .contains(".switchIfEmpty(Mono.error(() -> new NotFoundException(TrackEntity.class, id)))")
            .contains("private Mono<ResponseEntity<?>> uploadAuthorised(final UUID id, final FilePart file)");
    }

    @Test
    void shouldScopeTheVariantsAndDerivationOfOwnedDerivedAttachments() {

        final Map<String, MethodSpec> renditions
            = routes(ReactiveFileFixtures.ownedConfig(RENDITION, RENDITION_SEGMENT), ReactiveFileFixtures.rendition());
        final Map<String, MethodSpec> backdrop
            = routes(ReactiveFileFixtures.ownedConfig(BACKDROP, BACKDROP_SEGMENT), ReactiveFileFixtures.backdrop());

        assertThat(renditions.values()).allSatisfy(route -> assertThat(route.code.toString()).startsWith(READ_CHECK));
        assertThat(backdrop.values()).allSatisfy(route -> assertThat(route.code.toString()).startsWith(READ_CHECK));
    }

    @Test
    void shouldAddOnlyTheReadCheckToTheReadOnlyControllerOfOwnedRenditions() {

        final TypeSpec controller = controller(ReactiveFileFixtures.ownedConfig(RENDITION, RENDITION_SEGMENT),
            ReactiveFileFixtures.rendition());

        assertThat(methodNames(controller)).contains(FileOwnershipGate.REQUIRE_READABLE)
            .doesNotContain(FileOwnershipGate.REQUIRE_WRITABLE);
        assertThat(uncalledPrivateMethods(controller)).isEmpty();
    }

    @Test
    void shouldAddOnlyTheReadCheckToTheReadOnlyControllerOfOwnedDerivedFiles() {

        final TypeSpec controller
            = controller(ReactiveFileFixtures.ownedConfig(BACKDROP, BACKDROP_SEGMENT), ReactiveFileFixtures.backdrop());

        assertThat(methodNames(controller)).contains(FileOwnershipGate.REQUIRE_READABLE)
            .doesNotContain(FileOwnershipGate.REQUIRE_WRITABLE);
        assertThat(uncalledPrivateMethods(controller)).isEmpty();
    }

    @Test
    void shouldCallEveryPrivateMethodOfTheControllerOfOwnedUploadedAttachments() {

        final TypeSpec controller
            = controller(ReactiveFileFixtures.ownedConfig(ARTWORK, SEGMENT), ReactiveFileFixtures.artwork());

        assertThat(methodNames(controller)).contains(FileOwnershipGate.REQUIRE_READABLE,
            FileOwnershipGate.REQUIRE_WRITABLE);
        assertThat(uncalledPrivateMethods(controller)).isEmpty();
    }

    @Test
    void shouldLeaveTheControllerOfAnUnownedEntityAsItWas() {

        final String source = source(ReactiveFileFixtures.config(ARTWORK, SEGMENT), ReactiveFileFixtures.artwork());

        assertThat(source).doesNotContain("entityService")
            .doesNotContain("ownershipScopeResolver")
            .doesNotContain("requireReadable")
            .doesNotContain("Authorised");
    }

    // The row is read through the entity's own service, which the tenant-confined adapter answers empty for another
    // tenant's row: the check needs no scope, so none is injected, and a read and a write need the same thing.
    @Test
    void shouldGateRoutesScopedByTenantAloneBehindTheConfinedByIdRead() {

        final String source
            = source(ReactiveFileFixtures.tenantConfig(ARTWORK, SEGMENT), ReactiveFileFixtures.artwork());

        assertThat(source).as("the row is read through the entity's service, confined by its adapter")
            .contains("ReactorFlow.toFlux(entityService.findById(id)).next()")
            .contains("new NotFoundException(TrackEntity.class, id)")
            .contains("requireReadable(id).thenMany(")
            .contains("requireWritable(id).then(");
        assertThat(source).as("no ownership scope is resolved for a tenant alone")
            .doesNotContain("ReactiveScopeResolver")
            .doesNotContain("scopeFor")
            .doesNotContain("OwnershipPolicy");
    }

    @Test
    void shouldCallEveryPrivateMethodOfTheControllerOfTenantScopedAttachments() {

        final TypeSpec controller
            = controller(ReactiveFileFixtures.tenantConfig(ARTWORK, SEGMENT), ReactiveFileFixtures.artwork());

        assertThat(methodNames(controller)).contains(FileOwnershipGate.REQUIRE_READABLE,
            FileOwnershipGate.REQUIRE_WRITABLE);
        assertThat(uncalledPrivateMethods(controller)).isEmpty();
    }

    private static Map<String, MethodSpec> routes(final FileControllerGeneratorConfig config) {

        return routes(config, ReactiveFileFixtures.artwork());
    }

    private static
        Map<String, MethodSpec> routes(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        return new ReactiveFileSubResourceControllerGenerator(config, shape).generate().typeSpec.methodSpecs.stream()
            .filter(FileOwnershipGate::isRoute)
            .collect(Collectors.toMap(method -> method.name, Function.identity()));
    }

    private static TypeSpec controller(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        return new ReactiveFileSubResourceControllerGenerator(config, shape).generate().typeSpec;
    }

    private static List<String> methodNames(final TypeSpec controller) {

        return controller.methodSpecs.stream().map(method -> method.name).toList();
    }

    private static List<String> uncalledPrivateMethods(final TypeSpec controller) {

        final String bodies
            = controller.methodSpecs.stream().map(method -> method.code.toString()).collect(Collectors.joining("\n"));
        return controller.methodSpecs.stream()
            .filter(method -> method.modifiers.contains(Modifier.PRIVATE))
            .map(method -> method.name)
            .filter(name -> !Pattern.compile("\\b" + name + "\\(|::" + name + "\\b").matcher(bodies).find())
            .toList();
    }

    private static String source(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        return new ReactiveFileSubResourceControllerGenerator(config, shape).generate().toString();
    }
}
