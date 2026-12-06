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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves {@link ApiInfoConfig} from the {@code @ApiInfo}
 * annotation on the application class
 * ({@code @SpringBootApplication} / {@code @GenerateApplication}).
 *
 * <p>
 * Returns {@link ApiInfoConfig#disabled()} when the annotation is
 * absent — the framework's default {@code info} block still
 * applies via the {@code OpenApiAutoConfig} runtime properties.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiInfoConfig
 * @see    dev.daymor.ultimanexus.jvm.annotation.ApiInfo
 * @since  0.9.0
 */
public final class ApiInfoResolver {

    /** The {@code @ApiInfo} annotation FQN. */
    public static final String API_INFO_FQN = "dev.daymor.ultimanexus.jvm.annotation.ApiInfo";

    /** Shared attribute name for {@code name} on every contributing block. */
    private static final String NAME_ATTR = "name";

    /** Shared attribute name for {@code url} on every contributing block. */
    private static final String URL_ATTR = "url";

    /** The {@code @ApiInfo.title} attribute name. */
    private static final String TITLE_ATTR = "title";

    /** The {@code @ApiInfo.description} attribute name. */
    private static final String DESCRIPTION_ATTR = "description";

    /** The {@code @ApiInfo.version} attribute name. */
    private static final String VERSION_ATTR = "version";

    /** The {@code @ApiInfo.contact} attribute name. */
    private static final String CONTACT_ATTR = "contact";

    /** The {@code @ApiInfo.license} attribute name. */
    private static final String LICENSE_ATTR = "license";

    /** The {@code @ApiInfo.servers} attribute name. */
    private static final String SERVERS_ATTR = "servers";

    /** The {@code @ApiInfo.termsOfService} attribute name. */
    private static final String TERMS_OF_SERVICE_ATTR = "termsOfService";

    /** The {@code @ApiInfo.mediaTypeVendor} attribute name. */
    private static final String MEDIA_TYPE_VENDOR_ATTR = "mediaTypeVendor";

    /** The {@code @ApiInfo.versioning} attribute name. */
    private static final String VERSIONING_ATTR = "versioning";

    /** The {@code @Contact.email} attribute name. */
    private static final String CONTACT_EMAIL_ATTR = "email";

    private ApiInfoResolver() {

        // Not instantiable
    }

    /**
     * Resolves the {@link ApiInfoConfig} for the given application
     * class. Returns {@link ApiInfoConfig#disabled()} when the
     * class carries no {@code @ApiInfo}.
     *
     * @param  sourceType the application declaration.
     * @return            the resolved {@link ApiInfoConfig} —
     *                    never {@code null}.
     */
    public static ApiInfoConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> apiInfo = sourceType.annotation(API_INFO_FQN);

        if (apiInfo.isEmpty()) {

            return ApiInfoConfig.disabled();
        }
        final SourceAnnotation annotation = apiInfo.get();
        final ApiInfoConfig.Metadata metadata = new ApiInfoConfig.Metadata(annotation.stringArrayValue(SERVERS_ATTR),
            annotation.stringValue(TERMS_OF_SERVICE_ATTR).orElse(""), vendorOrDefault(annotation),
            annotation.enumValue(VERSIONING_ATTR).orElse(ApiInfoConfig.Metadata.STRATEGY_URL));
        return new ApiInfoConfig(true, annotation.stringValue(TITLE_ATTR).orElse(""),
            annotation.stringValue(DESCRIPTION_ATTR).orElse(""), annotation.stringValue(VERSION_ATTR).orElse(""),
            contactOf(annotation), licenseOf(annotation), metadata);
    }

    private static ApiInfoConfig.Contact contactOf(final SourceAnnotation annotation) {

        return annotation.annotationValue(CONTACT_ATTR)
            .map(nested -> new ApiInfoConfig.Contact(nested.stringValue(NAME_ATTR).orElse(""),
                nested.stringValue(CONTACT_EMAIL_ATTR).orElse(""), nested.stringValue(URL_ATTR).orElse("")))
            .orElse(ApiInfoConfig.Contact.EMPTY);
    }

    private static ApiInfoConfig.License licenseOf(final SourceAnnotation annotation) {

        return annotation.annotationValue(LICENSE_ATTR)
            .map(nested -> new ApiInfoConfig.License(nested.stringValue(NAME_ATTR).orElse(""),
                nested.stringValue(URL_ATTR).orElse("")))
            .orElse(ApiInfoConfig.License.EMPTY);
    }

    private static String vendorOrDefault(final SourceAnnotation annotation) {

        final String vendor = annotation.stringValue(MEDIA_TYPE_VENDOR_ATTR).orElse("");

        if (vendor.isEmpty()) {

            return ApiInfoConfig.Metadata.DEFAULT_MEDIA_TYPE_VENDOR;
        }
        return vendor;
    }
}
