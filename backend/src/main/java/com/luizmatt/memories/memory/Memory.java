package com.luizmatt.memories.memory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "memory")
@EntityListeners(AuditingEntityListener.class)
public class Memory {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.TIME)
	private UUID id;

	@Column(name = "title", nullable = false, length = 120)
	private String title;

	@Column(name = "description", nullable = false, length = 5000)
	private String description;

	@Column(name = "image_key", nullable = false, length = 100)
	private String imageKey;

	@Column(name = "favorite", nullable = false)
	private boolean favorite;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Memory() {
	}

	public Memory(String title, String description, String imageKey) {
		this.title = Objects.requireNonNull(title, "title must not be null");
		this.description = Objects.requireNonNull(description, "description must not be null");
		this.imageKey = Objects.requireNonNull(imageKey, "imageKey must not be null");
		this.favorite = false;
	}

	public boolean updateText(String title, String description) {
		boolean changed = false;
		if (title != null && !title.equals(this.title)) {
			this.title = title;
			changed = true;
		}
		if (description != null && !description.equals(this.description)) {
			this.description = description;
			changed = true;
		}
		return changed;
	}

	public void changeImageKey(String imageKey) {
		this.imageKey = Objects.requireNonNull(imageKey, "imageKey must not be null");
	}

	public void markFavorite(boolean favorite) {
		this.favorite = favorite;
	}

	public UUID getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public String getImageKey() {
		return imageKey;
	}

	public boolean isFavorite() {
		return favorite;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Memory other)) {
			return false;
		}
		UUID currentId = getId();
		return currentId != null && currentId.equals(other.getId());
	}

	@Override
	public int hashCode() {
		return getClass().hashCode();
	}
}
