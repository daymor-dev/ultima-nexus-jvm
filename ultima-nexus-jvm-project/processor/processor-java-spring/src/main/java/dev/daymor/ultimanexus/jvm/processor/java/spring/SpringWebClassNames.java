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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.ClassName;

/**
 * JavaPoet class names for the Spring web annotations and HTTP types a
 * generated controller binds its requests and shapes its responses with.
 *
 * <p>
 * Kept apart from {@link SpringClassNames}, which names the framework's own
 * contracts and the persistence and service types the generators wire, so each
 * holder stays one concern.
 * </p>
 *
 * {@snippet :
 *
 * ParameterSpec id = ParameterSpec.builder(UUID.class, "id").addAnnotation(SpringWebClassNames.PATH_VARIABLE).build();
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringClassNames
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class SpringWebClassNames {

    /** {@code @GetMapping}. */
    public static final ClassName GET_MAPPING = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "GetMapping");

    /** {@code @PathVariable}. */
    public static final ClassName PATH_VARIABLE
        = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "PathVariable");

    /** {@code @ModelAttribute}. */
    public static final ClassName MODEL_ATTRIBUTE
        = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "ModelAttribute");

    /** {@code @RequestBody}. */
    public static final ClassName REQUEST_BODY
        = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "RequestBody");

    /** Spring's {@code HttpStatus}. */
    public static final ClassName HTTP_STATUS = ClassName.get(SpringClassNames.Packages.SPRING_HTTP, "HttpStatus");

    /** Spring's {@code MediaType}. */
    public static final ClassName MEDIA_TYPE = ClassName.get(SpringClassNames.Packages.SPRING_HTTP, "MediaType");

    private SpringWebClassNames() {

        // Not instantiable
    }
}
