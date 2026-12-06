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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantObjectKeyTest {

    /** The tenant the ownership probes name. */
    private static final String ACME = "acme";

    @Test
    void aPlainTenantIsItsOwnSegment() {

        assertThat(TenantObjectKey.prefixOf("acme-corp_1")).isEqualTo("acme-corp_1/");
    }

    @Test
    void aPathLikeTenantClimbsNowhere() {

        assertThat(TenantObjectKey.segmentOf("..")).isEqualTo("%2E%2E");
        assertThat(TenantObjectKey.segmentOf("a/b")).isEqualTo("a%2Fb");
        assertThat(TenantObjectKey.segmentOf("a\\b")).doesNotContain("\\");
        assertThat(TenantObjectKey.segmentOf("x\u0000y\ny")).doesNotContain("\u0000").doesNotContain("\n");
    }

    @Test
    void theEncodingNeverMakesTwoTenantsShareOnePrefix() {

        assertThat(TenantObjectKey.prefixOf("a b")).isNotEqualTo(TenantObjectKey.prefixOf("a%20b"));
        assertThat(TenantObjectKey.prefixOf("a.b")).isNotEqualTo(TenantObjectKey.prefixOf("a%2Eb"));
        assertThat(TenantObjectKey.prefixOf("a")).isNotEqualTo(TenantObjectKey.prefixOf("A"));
    }

    @Test
    void aMultiByteTenantIsEncodedAsUtf8() {

        assertThat(TenantObjectKey.segmentOf("é")).isEqualTo("%C3%A9");
    }

    @Test
    void aBlankOrOverlongTenantIsRefused() {

        assertThatThrownBy(() -> TenantObjectKey.segmentOf(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TenantObjectKey.segmentOf("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TenantObjectKey.segmentOf("t".repeat(TenantObjectKey.MAX_TENANT_LENGTH + 1)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ownsOnlyTheKeysUnderItsPrefix() {

        assertThat(TenantObjectKey.owns(ACME, "acme/1-a.png")).isTrue();
        assertThat(TenantObjectKey.owns(ACME, "acmeco/1-a.png")).isFalse();
        assertThat(TenantObjectKey.owns(ACME, "1-a.png")).isFalse();
    }
}
