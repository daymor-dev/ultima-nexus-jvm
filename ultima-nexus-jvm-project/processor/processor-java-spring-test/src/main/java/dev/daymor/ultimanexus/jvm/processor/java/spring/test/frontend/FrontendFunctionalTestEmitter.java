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

import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendOwnershipModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionSet;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.AttachmentSamples;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.FtStoreCleanup;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.SecuredAccessMethods;

/**
 * Emits the generated frontend full-stack functional test.
 *
 * <p>
 * For an entity carrying {@code @GenerateFrontend} this emitter produces a
 * {@code {Entity}FrontendFT} that composes {@code FTFrontendFullstackTest} and
 * runs it against a live application over Testcontainers Postgres. The generated
 * test supplies the neutral {@code FrontendCreateForm} — the htmx UI path and
 * a coercible sample value per editable field — from the same view model the views were emitted from, so the
 * submitted form always matches the generated controller.
 * </p>
 *
 * <p>
 * Between tests the entity's store is emptied through the bean of the backend it is persisted through, exactly
 * as the REST functional test does it ({@link FtStoreCleanup}): a JDBC or jOOQ entity needs no JPA bean.
 * </p>
 *
 * <p>
 * A frontend that selected only the Vaadin backend is given no htmx test, since there is no htmx route to drive;
 * its data-binding is proven by the generated browserless render test. The picture and upload suites are mixed in
 * only for an entity that declares image renditions or offers an upload.
 * </p>
 *
 * <p>
 * A client-bound frontend is skipped: its data path reaches a remote backend over
 * the typed client, which the in-process generated test cannot stand up
 * generically. Its route and binding are still proven by the generated logic test;
 * the end-to-end client round-trip is a hand-written concern.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendFunctionalTestEmitter {

    /** The frontend FT class-name suffix. */
    private static final String FT_SUFFIX = "FrontendFT";

    /** The FT frontend capability sub-package. */
    private static final String FT_FRONTEND_PKG = SpringTestClassNames.FT_BASE_PKG + ".frontend";

    /** The FT mixin this test composes. */
    private static final ClassName FT_FRONTEND_FULLSTACK_TEST
        = ClassName.get(FT_FRONTEND_PKG, "FTFrontendFullstackTest");

    /** The FT mixin asserting each row of the list leads with its picture. */
    private static final ClassName FT_FRONTEND_THUMBNAIL_TEST
        = ClassName.get(FT_FRONTEND_PKG, "FTFrontendThumbnailTest");

    /** The FT mixin adding a file through the edit page. */
    private static final ClassName FT_FRONTEND_UPLOAD_TEST = ClassName.get(FT_FRONTEND_PKG, "FTFrontendUploadTest");

    /** The neutral create-form descriptor type. */
    private static final ClassName FRONTEND_CREATE_FORM = ClassName.get(FT_FRONTEND_PKG, "FrontendCreateForm");

    /** What the suite is given when the edit page offers no upload. */
    private static final CodeBlock NO_UPLOAD = CodeBlock.of("null");

    /** The attachment the generated suite adds a file to through the edit page. */
    private static final ClassName FRONTEND_UPLOAD = ClassName.get(FT_FRONTEND_PKG, "FrontendUpload");

    /** The {@code value} annotation-member name. */
    private static final String VALUE = FrontendTestClassNames.VALUE_MEMBER;

    /** The injected test client the suite drives the pages with. */
    private static final String CLIENT_FIELD = "client";

    private FrontendFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the frontend full-stack functional test, or {@code null} when the
     * entity requests no frontend.
     *
     * @param  metadata      the entity metadata
     * @param  view          the resolved neutral view model
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @param  securityRoles the resolved roles, carrying whether the
     *                       application is secured so every request must
     *                       carry a token
     * @param  storeFiles    the entity's attachments; when one declares image
     *                       renditions, the suite asserts every created row leads
     *                       with its picture
     * @param  tablesPackage the package holding the jOOQ code generator's
     *                       {@code Tables} class, which a jOOQ entity's rows are
     *                       deleted through between tests
     * @return               the generated file, or {@code null} when no frontend
     *                       applies
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final FrontendViewModel view, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile, final SecurityRolesResolver.SecurityRoles securityRoles,
        final StoreFileConfigs storeFiles, final String tablesPackage) {

        if (view == null
            || view.clientBound()
            || !view.rendersFor(FrontendViewModel.HTMX)
            || needsParentRow(metadata, view)) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final String className = metadata.entitySimpleName() + FT_SUFFIX;

        final String thumbnailPath
            = storeFiles.firstImageRenditionSet().map(FrontendFunctionalTestEmitter::thumbnailPath).orElse(null);
        final CodeBlock upload = upload(metadata, storeFiles);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("Frontend full-stack functional test for {@link $T}.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SuiteWebStack.servingViews().springBootTestOnRandomPort().build())
            .addAnnotation(SpringTestClassNames.AUTO_CONFIGURE_REST_TEST_CLIENT)
            .addAnnotation(SecuredAccessMethods.importAnnotation(securityRoles, VALUE))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterface(FT_FRONTEND_FULLSTACK_TEST);

        if (FtStoreCleanup.cleansThroughEntityManagerFactory(metadata)) {

            typeBuilder.addSuperinterface(SpringTestClassNames.FT_JPA_TEST_BASE);
        }

        if (thumbnailPath != null) {

            typeBuilder.addSuperinterface(FT_FRONTEND_THUMBNAIL_TEST);
        }

        if (!NO_UPLOAD.equals(upload)) {

            typeBuilder.addSuperinterface(FT_FRONTEND_UPLOAD_TEST);
        }

        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);

        typeBuilder.addField(autowiredField(SpringTestClassNames.REST_TEST_CLIENT, CLIENT_FIELD));
        FtStoreCleanup.addStoreField(typeBuilder, metadata);

        if (securityRoles.applicationSecured()) {

            typeBuilder.addField(autowiredField(SpringTestClassNames.JWT_TEST_FACTORY, "jwtTestFactory"));
            SecuredAccessMethods.addAuthenticationOnly(typeBuilder, securityRoles, OwnershipTestPlan.resolve(metadata));
        } else {

            // Keyed on the application, never on this entity: left on, the chain answers a browser-shaped
            // request 401 instead of the expected redirect.
            typeBuilder.addAnnotation(SecuredAccessMethods.chainDisabledPropertySource());
        }

        addTenantBinding(typeBuilder, metadata, securityRoles);
        typeBuilder.addMethod(FtStoreCleanup.storeAccessMethod(metadata, tablesPackage));
        typeBuilder.addMethod(getBasePathMethod(EmitterSupport.apiPath(metadata.restPath())));
        typeBuilder
            .addMethod(frontendCreateFormMethod(view, FrontendOwnershipModel.of(metadata), thumbnailPath, upload));

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static void addTenantBinding(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata,
        final SecurityRolesResolver.SecurityRoles securityRoles) {

        TenantTestBinding.addHttpTenantSource(typeBuilder, metadata, securityRoles);

        if (TenantTestBinding.applies(metadata)) {

            TenantTestBinding.addContextBinding(typeBuilder);
            typeBuilder.addMethod(TenantTestBinding.bindThenCleanBeforeEach());
            typeBuilder.addMethod(TenantTestBinding.tenantGetClient(CLIENT_FIELD, securityRoles.tenantResolver()));
        } else {

            typeBuilder.addMethod(EmitterSupport.cleanDatabaseBeforeEach());
            typeBuilder.addMethod(getClientMethod());
        }
    }

    // A relationship the row cannot be stored without has to name a row that exists, and this test stores none: it
    // submits the form with nothing chosen, which the store refuses. Its relationship is the REST suites' to cover,
    // which store the parent first.
    private static boolean needsParentRow(final EntityMetadata metadata, final FrontendViewModel view) {

        return metadata.properties()
            .stream()
            .anyMatch(property -> !property.isNullable()
                && property.isRelationship()
                && property.relationship().isToOne()
                && view.editableFields().stream().anyMatch(field -> field.name().equals(property.fieldName())));
    }

    // The owner is never a form input -- the server decides it -- so the form the test submits carries
    // none, exactly as the generated view renders it. A field shown with a relationship is left out as well: the
    // test chooses no relationship, so the server stores nothing for it and the page cannot show a value back.
    private static MethodSpec frontendCreateFormMethod(
        final FrontendViewModel view, final FrontendOwnershipModel ownership, final @Nullable String thumbnailPath,
        final CodeBlock upload) {

        final CodeBlock.Builder values = CodeBlock.builder().add("$T.of(", ClassName.get(Map.class));
        boolean first = true;

        for (final FrontendFieldModel field: ownership.inputFields(view.editableFields())) {

            if (field.link().toOne() || field.presentation().conditional()) {

                continue;
            }

            if (!first) {

                values.add(", ");
            }
            values.add("$S, $L", field.name(), FrontendSampleValue.expression(field));
            first = false;
        }
        values.add(")");

        return MethodSpec.methodBuilder("frontendCreateForm")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(FRONTEND_CREATE_FORM)
            .addStatement("return new $T($S, $L, $S, $L)", FRONTEND_CREATE_FORM, view.uiBasePath(), values.build(),
                thumbnailPath, upload)
            .build();
    }

    // The attachment the edit page adds a file to: one storing what it is sent takes a sample of its declared
    // type; failing that, the picture's source takes a generated image, since an attachment deriving renditions
    // refuses bytes that are no image. A screen bound to a reactive service offers no upload at all.
    private static CodeBlock upload(final EntityMetadata metadata, final StoreFileConfigs storeFiles) {

        final StoreFileConfig unexamined = storeFiles.firstUnexamined();

        if (metadata.adapterPlan().isReactive()) {

            return NO_UPLOAD;
        }

        if (unexamined.enabled()) {

            final String type = sampleTypeOf(unexamined);

            return CodeBlock.of("new $T($S, $S, $S, false)", FRONTEND_UPLOAD, unexamined.name(), type,
                AttachmentSamples.filenameFor(type));
        }
        return storeFiles.firstImageRenditionSet()
            .map(ImageRenditionSet::source)
            .flatMap(FrontendFunctionalTestEmitter::imageUpload)
            .orElse(NO_UPLOAD);
    }

    private static String sampleTypeOf(final StoreFileConfig attachment) {

        if (attachment.contentTypes().isEmpty()) {

            return "text/plain";
        }
        return AttachmentSamples.contentTypeFor(attachment.contentTypes().getFirst());
    }

    private static Optional<CodeBlock> imageUpload(final StoreFileConfig source) {

        return Stream.of("image/png", "image/jpeg")
            .filter(source.contentTypes()::contains)
            .findFirst()
            .map(type -> CodeBlock.of("new $T($S, $S, $S, true)", FRONTEND_UPLOAD, source.name(), type,
                AttachmentSamples.filenameFor(type)));
    }

    // The smallest rendition: the list offers every one in its srcset, and the fallback source is the
    // smallest one filling the thumbnail, so the first declared size is always among the addresses.
    private static String thumbnailPath(final ImageRenditionSet images) {

        return "/" + images.renditions().name() + "/variants/" + images.variants().getFirst().name();
    }

    private static FieldSpec autowiredField(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }

    private static MethodSpec getClientMethod() {

        return MethodSpec.methodBuilder("getClient")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT)
            .addStatement("return $T.of(client)", SpringTestClassNames.HTTP_TEST_CLIENTS)
            .build();
    }

    private static MethodSpec getBasePathMethod(final String basePath) {

        return MethodSpec.methodBuilder("getBasePath")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", basePath)
            .build();
    }
}
