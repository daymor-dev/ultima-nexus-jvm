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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;

/**
 * {@link HandlerMethodArgumentResolver} that binds the framework's pagination
 * query parameters into a {@link FindAllQuery} for Spring MVC controller
 * methods declared with a {@link FindAllQuery} parameter.
 *
 * <p>
 * The parameters themselves — {@code page}, {@code size}, {@code sort},
 * {@code total}, {@code cursor}, {@code after}, {@code before},
 * {@code expand} — and the rules for reading them are
 * {@link PageQueryParser}'s, shared with the reactive stack's resolver so both
 * honour them identically. This class only supplies the servlet request's
 * parameters to it.
 * </p>
 *
 * <p>
 * The resolver is registered by the companion auto-configuration module
 * {@code configuration-spring-pagination}.
 * </p>
 *
 * {@snippet :
 *
 * PageRequestArgumentResolver resolver = new PageRequestArgumentResolver(properties, cursorEncoder);
 * }
 *
 * @author Malcolm Rozé
 * @see    PageQueryParser
 * @see    FindAllQuery
 * @since  0.9.0
 */
public final class PageRequestArgumentResolver implements HandlerMethodArgumentResolver {

    /** The shared parameter-parsing rules. */
    private final PageQueryParser parser;

    /**
     * Creates a resolver using the given runtime configuration and cursor
     * encoder.
     *
     * @param properties    The pagination configuration.
     * @param cursorEncoder The cursor encoder.
     */
    public PageRequestArgumentResolver(final PaginationProperties properties, final CursorEncoder cursorEncoder) {

        this.parser = new PageQueryParser(properties, cursorEncoder);
    }

    @Override
    public boolean supportsParameter(final MethodParameter parameter) {

        return FindAllQuery.class.equals(parameter.getParameterType());
    }

    @Override
    public @Nullable Object resolveArgument(
        final MethodParameter parameter, final @Nullable ModelAndViewContainer mavContainer,
        final NativeWebRequest webRequest, final @Nullable WebDataBinderFactory binderFactory) {

        final HttpServletRequest servletRequest = webRequest.getNativeRequest(HttpServletRequest.class);

        if (servletRequest == null) {

            return parser.defaults();
        }
        return parser.parse(parametersOf(servletRequest));
    }

    private static PageQueryParameters parametersOf(final HttpServletRequest request) {

        return name -> {

            final String[] values = request.getParameterValues(name);

            if (values == null) {

                return List.of();
            }
            return List.of(values);
        };
    }
}
