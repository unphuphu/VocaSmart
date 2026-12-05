package com.vocasmart.user;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "app_user")
public class AppUser {

	public static final int DEFAULT_DAILY_GOAL = 25;

	public static final String DEFAULT_TIMEZONE = "Asia/Ho_Chi_Minh";

	@Id
	@GeneratedValue
	private UUID id;

	@Column(nullable = false, length = 30)
	private String username;

	@Column(name = "display_name", nullable = false, length = 60)
	private String displayName;

	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	@Column(name = "daily_goal", nullable = false)
	private int dailyGoal = DEFAULT_DAILY_GOAL;

	@Column(nullable = false, length = 64)
	private String timezone = DEFAULT_TIMEZONE;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Theme theme = Theme.SYSTEM;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected AppUser() {
	}

	public AppUser(String username, String displayName, String passwordHash, Instant createdAt) {
		this.username = username;
		this.displayName = displayName;
		this.passwordHash = passwordHash;
		this.createdAt = createdAt;
	}

	public UUID getId() {
		return id;
	}

	public String getUsername() {
		return username;
	}

	public String getDisplayName() {
		return displayName;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public int getDailyGoal() {
		return dailyGoal;
	}

	public String getTimezone() {
		return timezone;
	}

	public ZoneId zone() {
		return ZoneId.of(timezone);
	}

	public Theme getTheme() {
		return theme;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void changeDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public void changeDailyGoal(int dailyGoal) {
		this.dailyGoal = dailyGoal;
	}

	public void changeTimezone(String timezone) {
		this.timezone = timezone;
	}

	public void changeTheme(Theme theme) {
		this.theme = theme;
	}

	public void changePasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

}
