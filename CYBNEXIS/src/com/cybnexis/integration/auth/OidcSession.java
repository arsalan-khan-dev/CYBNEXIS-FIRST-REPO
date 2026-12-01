package com.cybnexis.integration.auth;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class OidcSession {

    private String accessToken;
    private String refreshToken;
    private String idToken;
    private String subject;
    private Instant expiresAt;
    private final Set<String> roles = new LinkedHashSet<>();

    public synchronized void update(String accessToken, String refreshToken,
                                    String idToken, String subject,
                                    Instant expiresAt, Set<String> roles) {
        if (accessToken == null || accessToken.isBlank()
                || subject == null || subject.isBlank()
                || expiresAt == null) {
            throw new IllegalArgumentException(
                    "A valid access token, subject, and expiry are required.");
        }
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.idToken = idToken;
        this.subject = subject;
        this.expiresAt = expiresAt;
        this.roles.clear();
        if (roles != null) this.roles.addAll(roles);
    }

    public void replaceWith(OidcSession source) {
        if (source == null || source == this) {
            throw new IllegalArgumentException("A different authenticated session is required.");
        }
        SessionSnapshot snapshot = source.snapshot();
        if (snapshot.accessToken() == null || snapshot.accessToken().isBlank()
                || snapshot.subject() == null || snapshot.subject().isBlank()
                || snapshot.expiresAt() == null
                || !snapshot.expiresAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("The OIDC session is empty or expired.");
        }
        update(snapshot.accessToken(), snapshot.refreshToken(), snapshot.idToken(),
                snapshot.subject(), snapshot.expiresAt(), snapshot.roles());
    }

    public synchronized String getAccessToken() {
        return accessToken;
    }

    public synchronized String getRefreshToken() {
        return refreshToken;
    }

    public synchronized String getIdToken() {
        return idToken;
    }

    public synchronized String getSubject() {
        return subject;
    }

    public synchronized Instant getExpiresAt() {
        return expiresAt;
    }

    public synchronized Set<String> getRoles() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(roles));
    }

    public synchronized boolean isExpired(Instant now) {
        return accessToken == null || accessToken.isBlank()
                || expiresAt == null || !expiresAt.isAfter(now);
    }

    public synchronized void clear() {
        accessToken = null;
        refreshToken = null;
        idToken = null;
        subject = null;
        expiresAt = null;
        roles.clear();
    }

    public synchronized boolean isAuthenticated() {
        return accessToken != null && !accessToken.isBlank()
                && subject != null && !subject.isBlank()
                && expiresAt != null && expiresAt.isAfter(Instant.now());
    }

    private synchronized SessionSnapshot snapshot() {
        return new SessionSnapshot(accessToken, refreshToken, idToken,
                subject, expiresAt, new LinkedHashSet<>(roles));
    }

    private record SessionSnapshot(String accessToken, String refreshToken,
                                   String idToken, String subject,
                                   Instant expiresAt, Set<String> roles) {}
}
