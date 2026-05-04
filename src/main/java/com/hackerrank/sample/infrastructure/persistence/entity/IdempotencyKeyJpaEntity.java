package com.hackerrank.sample.infrastructure.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKeyJpaEntity {

    @Id
    private String key;

    @Column(nullable = false)
    private boolean locked;

    @Column(name = "expires_at", nullable = false)
    private Long expiresAt;

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }
    public Long getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Long expiresAt) { this.expiresAt = expiresAt; }
}
