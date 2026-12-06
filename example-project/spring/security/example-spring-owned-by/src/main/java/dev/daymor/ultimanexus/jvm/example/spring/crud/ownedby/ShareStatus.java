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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

/**
 * The lifecycle of a share on any of the three stores: an invitation, accepted or declined by the invitee, revoked
 * by the inviter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum ShareStatus {

    /** Initial state: the invitation was sent and awaits the invitee. */
    INVITED,

    /** The invitee accepted, which opens the shared row to them for reading. */
    ACCEPTED,

    /** The invitee declined. */
    DECLINED,

    /** The inviter withdrew the invitation or the access it gave. */
    REVOKED
}
