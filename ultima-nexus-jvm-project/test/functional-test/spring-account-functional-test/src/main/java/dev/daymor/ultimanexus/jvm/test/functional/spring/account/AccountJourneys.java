/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

/**
 * The journeys every application that adds the account starter should pass against its own configuration, over the
 * real HTTP stack and a real database.
 *
 * <p>
 * An application implements it in a {@code @SpringBootTest(webEnvironment = RANDOM_PORT)} test, supplies the port, the
 * {@link CapturedAccountMails inbox} its notification port records into and the step-up window it configured, and
 * runs the suite.
 * </p>
 *
 * {@snippet :
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class AccountJourneysFT implements AccountJourneys {
 *
 *     @LocalServerPort
 *     int port;
 *
 *     @Override
 *     public int port() {
 *
 *         return port;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SessionJourneys
 * @see    CredentialJourneys
 * @see    PrivacyJourneys
 * @see    BrowserJourneys
 * @see    ProviderJourneys
 * @since  0.9.0
 */
public interface AccountJourneys
    extends SessionJourneys, CredentialJourneys, PrivacyJourneys, BrowserJourneys, ProviderJourneys {}
