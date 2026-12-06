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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

/**
 * A folder that may sit inside another folder of the same owner, the shape of an owned
 * entity whose rows reference each other.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Entity
@Table(name = "owned_folder")
class OwnedFolder {

    /** The primary key. */
    @Id
    private UUID id;

    /** The subject the folder belongs to. */
    @Column(name = "owner")
    private String owner;

    /** The folder this one sits in, or {@code null} at the top. */
    @ManyToOne
    @JoinColumn(name = "parent_id")
    private @Nullable OwnedFolder parent;

    /**
     * Creates a folder.
     *
     * @param folderId    the primary key.
     * @param folderOwner the owning subject.
     * @param container   the folder it sits in, or {@code null}.
     */
    OwnedFolder(final UUID folderId, final String folderOwner, final @Nullable OwnedFolder container) {

        this.id = folderId;
        this.owner = folderOwner;
        this.parent = container;
    }

    /** The no-argument constructor the persistence provider instantiates through. */
    protected OwnedFolder() {

        this(UUID.randomUUID(), "", null);
    }

    UUID getId() {

        return id;
    }
}
