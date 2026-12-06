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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.net.URI;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ActionLocation}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionLocationTest {

    /** The identifier of the created row. */
    private static final int ID = 7;

    /** The action's path segment. */
    private static final String STARTER = "starter";

    @Test
    void shouldReplaceTheActionSegmentWithTheIdentifierUnderTheRequestedPrefix() {

        final URI location = ActionLocation.of(URI.create("http://host:8080/api/playlists/starter"), STARTER, ID);

        assertThat(location).hasToString("http://host:8080/api/playlists/7");
    }

    @Test
    void shouldDropTheQueryAndTrailingSlash() {

        final URI location
            = ActionLocation.of(URI.create("http://host/playlists/starter/?dryRun=true"), STARTER, "a b");

        assertThat(location.getRawPath()).isEqualTo("/playlists/a%20b");
        assertThat(location.getRawQuery()).isNull();
    }

    @Test
    void shouldRefuseRequestThatDoesNotEndWithTheActionSegment() {

        assertThatThrownBy(() -> ActionLocation.of(URI.create("http://host/playlists/other"), STARTER, ID))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(STARTER);
    }
}
