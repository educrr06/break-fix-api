package com.educrr06.breakfixapi.auth;

import java.time.LocalDateTime;

import lombok.Getter;

@Getter
public class LoginAttempt {
    private Integer attempts;

    private LocalDateTime lastAttempt;

    public LoginAttempt(Integer attempts, LocalDateTime lastAttempt) {
        this.attempts = attempts;
        this.lastAttempt = lastAttempt;
    }

    public void updateAttempts() {
        this.attempts++;
        this.lastAttempt = LocalDateTime.now();
    }
}
