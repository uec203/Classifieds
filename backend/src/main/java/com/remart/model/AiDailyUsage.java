package com.remart.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_daily_usage", uniqueConstraints = @UniqueConstraint(columnNames = {"identifier", "usageDate"}))
public class AiDailyUsage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String identifier;

    @Column(nullable = false)
    private String usageDate;

    private int count = 1;
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getIdentifier() { return identifier; }
    public void setIdentifier(String identifier) { this.identifier = identifier; }
    public String getUsageDate() { return usageDate; }
    public void setUsageDate(String usageDate) { this.usageDate = usageDate; }
    public int getCount() { return count; }
    public void setCount(int count) { this.count = count; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
