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

package dev.daymor.ultimanexus.kmp.client

import kotlin.test.Test
import kotlin.test.assertEquals

/** The status-to-kind table every part of the client shares, so a transport and a bulk answer cannot disagree. */
class FailureKindOfStatusTest {

    @Test
    fun theCredentialStatusesAreSeparatedFromEachOther() {
        assertEquals(KmpFailureKind.UNAUTHENTICATED, KmpFailureKind.ofHttpStatus(401))
        assertEquals(KmpFailureKind.FORBIDDEN, KmpFailureKind.ofHttpStatus(403))
    }

    @Test
    fun aMissingOrGoneRecordIsNotFound() {
        assertEquals(KmpFailureKind.NOT_FOUND, KmpFailureKind.ofHttpStatus(404))
        assertEquals(KmpFailureKind.NOT_FOUND, KmpFailureKind.ofHttpStatus(410))
    }

    @Test
    fun aRefusedValueIsInvalidWhicheverStatusTheServerChose() {
        assertEquals(KmpFailureKind.INVALID, KmpFailureKind.ofHttpStatus(400))
        assertEquals(KmpFailureKind.INVALID, KmpFailureKind.ofHttpStatus(422))
    }

    @Test
    fun anUploadTheServerRefusesForItsSizeOrTypeIsInvalid() {
        assertEquals(KmpFailureKind.INVALID, KmpFailureKind.ofHttpStatus(413))
        assertEquals(KmpFailureKind.INVALID, KmpFailureKind.ofHttpStatus(415))
    }

    @Test
    fun aLostRaceIsAConflict() {
        assertEquals(KmpFailureKind.CONFLICT, KmpFailureKind.ofHttpStatus(409))
        assertEquals(KmpFailureKind.CONFLICT, KmpFailureKind.ofHttpStatus(412))
    }

    @Test
    fun tooManyRequestsIsThrottled() {
        assertEquals(KmpFailureKind.THROTTLED, KmpFailureKind.ofHttpStatus(429))
    }

    @Test
    fun aServerThatGaveUpWaitingIsATimeout() {
        assertEquals(KmpFailureKind.TIMEOUT, KmpFailureKind.ofHttpStatus(408))
        assertEquals(KmpFailureKind.TIMEOUT, KmpFailureKind.ofHttpStatus(504))
    }

    @Test
    fun everyOtherServerStatusIsAServerError() {
        assertEquals(KmpFailureKind.SERVER_ERROR, KmpFailureKind.ofHttpStatus(500))
        assertEquals(KmpFailureKind.SERVER_ERROR, KmpFailureKind.ofHttpStatus(503))
        assertEquals(KmpFailureKind.SERVER_ERROR, KmpFailureKind.ofHttpStatus(599))
    }

    @Test
    fun aStatusNobodyMappedIsUnknownRatherThanGuessed() {
        assertEquals(KmpFailureKind.UNKNOWN, KmpFailureKind.ofHttpStatus(null))
        assertEquals(KmpFailureKind.UNKNOWN, KmpFailureKind.ofHttpStatus(200))
        assertEquals(KmpFailureKind.UNKNOWN, KmpFailureKind.ofHttpStatus(302))
        assertEquals(KmpFailureKind.UNKNOWN, KmpFailureKind.ofHttpStatus(418))
    }
}
