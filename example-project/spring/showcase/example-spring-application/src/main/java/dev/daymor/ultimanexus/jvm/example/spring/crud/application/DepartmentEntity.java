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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import java.io.Serial;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.SoftDelete;
import org.hibernate.proxy.HibernateProxy;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * JPA entity representing a department persisted in the database.
 *
 * <p>
 * {@code DepartmentEntity} is the persistence model for the department
 * resource. It implements the framework's {@link Identifiable}
 * contract and provides a builder pattern for convenient
 * construction. A department belongs to at most one
 * {@link CompanyEntity} via a {@code @ManyToOne} relationship.
 * Hibernate's {@code @SoftDelete} converts physical deletes into
 * logical deletes. The identity methods ({@code equals},
 * {@code hashCode}, {@code compareTo}) are Hibernate-proxy-aware
 * to handle lazy-loading correctly.
 * </p>
 *
 * {@snippet :
 *
 * CompanyEntity company = CompanyEntity.builder().name("Acme Corporation").status(CompanyStatus.ACTIVE).build();
 *
 * DepartmentEntity department = DepartmentEntity.builder().title("Engineering").company(company).build();
 *
 * // Use toBuilder for modified copies
 * DepartmentEntity renamed = department.toBuilder().title("Software Engineering").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyEntity
 * @see    Identifiable
 * @since  0.9.0
 */
@Entity
@Table(name = "department")
@EntityListeners(AuditingEntityListener.class)
@SoftDelete
public class DepartmentEntity implements Identifiable<UUID> {

    @Serial
    private static final long serialVersionUID = 7419528634902175308L;

    /** The unique identifier of the department. */
    @Id
    @Nullable
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false)
    private UUID id;

    /** The title of the department (non-nullable). */
    @Column(nullable = false)
    private String title;

    /** The company (eager — @SoftDelete on CompanyEntity forbids LAZY per HHH-17463). */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    @Nullable
    private CompanyEntity company;

    /** Optimistic lock version. */
    @Version
    @Nullable
    private Long version;

    /** Creation timestamp (set once, never updated). */
    @CreatedDate
    @Column(updatable = false)
    @Nullable
    private Instant createdAt;

    /** Last modification timestamp. */
    @LastModifiedDate
    @Nullable
    private Instant lastModifiedAt;

    DepartmentEntity() {}

    private DepartmentEntity(
        @Nullable final UUID id, final String title, @Nullable final CompanyEntity company,
        @Nullable final Long version, @Nullable final Instant createdAt, @Nullable final Instant lastModifiedAt) {

        this.id = id;
        this.title = title;
        this.company = company;
        this.version = version;
        this.createdAt = createdAt;
        this.lastModifiedAt = lastModifiedAt;
    }

    /**
     * Creates a new builder for constructing
     * {@code DepartmentEntity} instances.
     *
     * @return a new builder
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Creates a builder pre-populated with this entity's current
     * field values.
     *
     * @return a pre-populated builder
     */
    public Builder toBuilder() {

        return new Builder().id(this.id)
            .title(this.title)
            .company(this.company)
            .version(this.version)
            .createdAt(this.createdAt)
            .lastModifiedAt(this.lastModifiedAt);
    }

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    /**
     * Returns the title of the department.
     *
     * @return the department title
     */
    public String getTitle() {

        return title;
    }

    /**
     * Returns the company this department belongs to.
     *
     * @return the parent company, or {@code null} if unassigned
     */
    @Nullable
    public CompanyEntity getCompany() {

        return company;
    }

    /**
     * Returns the optimistic lock version.
     *
     * @return the version, or {@code null} for new entities
     */
    @Nullable
    public Long getVersion() {

        return version;
    }

    /**
     * Returns the creation timestamp.
     *
     * @return the creation time, or {@code null} before persist
     */
    @Nullable
    public Instant getCreatedAt() {

        return createdAt;
    }

    /**
     * Returns the last modification timestamp.
     *
     * @return the last modification time, or {@code null}
     */
    @Nullable
    public Instant getLastModifiedAt() {

        return lastModifiedAt;
    }

    @Override
    public final boolean equals(final Object obj) {

        if (obj == null) {

            return false;
        }
        final Class<?> thisEffectiveClass;

        if (this instanceof final HibernateProxy hibernateProxy) {

            thisEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            thisEffectiveClass = this.getClass();
        }
        final Class<?> oEffectiveClass;

        if (obj instanceof final HibernateProxy hibernateProxy) {

            oEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            oEffectiveClass = obj.getClass();
        }

        if (thisEffectiveClass != oEffectiveClass) {

            return false;
        }
        return this == obj || (getId() != null && getId().equals(((Identifiable<?>) obj).getId()));
    }

    @Override
    public final int hashCode() {

        int notNull = 0;

        if (getId() != null) {

            notNull = 1;
        }

        if (this instanceof final HibernateProxy hibernateProxy) {

            return Objects.hash(getId(), hibernateProxy.getHibernateLazyInitializer().getPersistentClass().hashCode(),
                notNull);
        }
        return Objects.hash(getId(), getClass().hashCode(), notNull);
    }

    @Override
    public final int compareTo(final Identifiable<UUID> object) {

        Objects.requireNonNull(object, "The object to be compared to mustn't be null.");
        final Class<?> thisEffectiveClass;

        if (this instanceof final HibernateProxy hibernateProxy) {

            thisEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            thisEffectiveClass = this.getClass();
        }
        final Class<?> oEffectiveClass;

        if (object instanceof final HibernateProxy hibernateProxy) {

            oEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            oEffectiveClass = object.getClass();
        }

        if (thisEffectiveClass != oEffectiveClass) {

            throw new ClassCastException("The object to be compared to must be of the same type.");
        }
        Objects.requireNonNull(object.getId(), "The object to be compared must have an ID.");

        if (getId() == null) {

            return -1;
        }
        return getId().compareTo(object.getId());
    }

    /**
     * Builder for constructing {@link DepartmentEntity} instances.
     */
    public static final class Builder {

        /** The unique identifier. */
        @Nullable
        private UUID id;

        /** The department title. */
        @Nullable
        private String title;

        /** The parent company. */
        @Nullable
        private CompanyEntity company;

        /** The optimistic lock version. */
        @Nullable
        private Long version;

        /** The creation timestamp. */
        @Nullable
        private Instant createdAt;

        /** The last modification timestamp. */
        @Nullable
        private Instant lastModifiedAt;

        private Builder() {}

        /**
         * Sets the unique identifier.
         *
         * @param  id the identifier
         * @return    this builder
         */
        public Builder id(@Nullable final UUID id) {

            this.id = id;
            return this;
        }

        /**
         * Sets the department title.
         *
         * @param  title the title
         * @return       this builder
         */
        public Builder title(@Nullable final String title) {

            this.title = title;
            return this;
        }

        /**
         * Sets the parent company.
         *
         * @param  company the company
         * @return         this builder
         */
        public Builder company(@Nullable final CompanyEntity company) {

            this.company = company;
            return this;
        }

        /**
         * Sets the optimistic lock version.
         *
         * @param  version the version
         * @return         this builder
         */
        public Builder version(@Nullable final Long version) {

            this.version = version;
            return this;
        }

        /**
         * Sets the creation timestamp.
         *
         * @param  createdAt the timestamp
         * @return           this builder
         */
        public Builder createdAt(@Nullable final Instant createdAt) {

            this.createdAt = createdAt;
            return this;
        }

        /**
         * Sets the last modification timestamp.
         *
         * @param  lastModifiedAt the timestamp
         * @return                this builder
         */
        public Builder lastModifiedAt(@Nullable final Instant lastModifiedAt) {

            this.lastModifiedAt = lastModifiedAt;
            return this;
        }

        /**
         * Builds a new {@link DepartmentEntity} from the configured
         * values.
         *
         * @return a new entity instance
         */
        public DepartmentEntity build() {

            return new DepartmentEntity(id, title, company, version, createdAt, lastModifiedAt);
        }
    }
}
