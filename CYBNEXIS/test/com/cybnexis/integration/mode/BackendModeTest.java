package com.cybnexis.integration.mode;

import com.cybnexis.integration.CentralApiClient;
import com.cybnexis.integration.CentralApiException;
import com.cybnexis.integration.CentralApiProperties;
import com.cybnexis.integration.auth.OidcDesktopProperties;
import com.cybnexis.integration.auth.OidcSession;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

public final class BackendModeTest {

    private BackendModeTest() {}

    public static void main(String[] args) throws Exception {
        testCentralOnlyModeSelection();
        testDefaultLegacy();
        testInvalidConfigurationIsNotPresentedAsNormalLegacy();
        testExplicitCentralRequiresAuthentication();
        testMissingOidcConfiguration();
        testMissingCentralApiConfiguration();
        testNoSilentCentralFallback();
        testExpiredSession();
        testCentralSessionExpiryAfterStartup();
        testCentralAuthenticationFailureDoesNotFallback();
        System.out.println("Backend mode tests passed (10 cases).");
    }

    private static void testCentralOnlyModeSelection() {
        if (!BackendModeConfiguration.of(BackendMode.CENTRAL).isCentralOnly()
                || BackendModeConfiguration.of(BackendMode.LEGACY).isCentralOnly()
                || BackendModeConfiguration.invalid("Invalid mode.")
                        .isCentralOnly()) {
            throw new AssertionError(
                    "Desktop startup must accept only a valid CENTRAL configuration.");
        }
    }

    private static void testDefaultLegacy() {
        BackendModeRouter router = legacyRouter();
        if (!router.isLegacy() || router.isCentralOperational()
                || !router.getStatusLabel().equals("LEGACY")) {
            throw new AssertionError("LEGACY must be the default operational mode.");
        }
    }

    private static void testInvalidConfigurationIsNotPresentedAsNormalLegacy() {
        BackendModeRouter router = new BackendModeRouter(
                BackendModeConfiguration.invalid("Invalid backend mode."),
                null, disabledOidc(), new OidcSession());
        if (!router.isLegacy()
                || !"LEGACY - CONFIG WARNING".equals(router.getStatusLabel())
                || router.isCentralRequested()) {
            throw new AssertionError(
                    "Invalid configuration must expose its LEGACY downgrade.");
        }
    }

    private static void testExplicitCentralRequiresAuthentication() throws Exception {
        BackendModeRouter router = centralRouter(disabledOidc(), new OidcSession());
        try {
            router.verifyCentralStartup();
            throw new AssertionError("Central startup must reject missing OIDC configuration.");
        } catch (CentralApiException ex) {
            if (!"OIDC_NOT_CONFIGURED".equals(ex.getCode())
                    || router.isCentralOperational()
                    || !router.isCentralRequested()) {
                throw new AssertionError("Central OIDC prerequisite mapping failed.");
            }
        }
    }

    private static void testMissingOidcConfiguration() throws Exception {
        BackendModeRouter router = centralRouter(disabledOidc(), new OidcSession());
        try {
            router.requireCentralOperation();
            throw new AssertionError("Unavailable central mode must be blocked.");
        } catch (CentralApiException ex) {
            if (!"CENTRAL_MODE_UNAVAILABLE".equals(ex.getCode())) {
                throw new AssertionError("Central unavailable guard failed.");
            }
        }
    }

    private static void testMissingCentralApiConfiguration() throws Exception {
        BackendModeRouter router = new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                null, disabledOidc(), new OidcSession());
        try {
            router.verifyCentralStartup();
            throw new AssertionError("Missing central API configuration must be blocked.");
        } catch (CentralApiException ex) {
            if (!"CENTRAL_MODE_UNAVAILABLE".equals(ex.getCode())
                    || router.isLegacy() || router.isCentralOperational()) {
                throw new AssertionError(
                        "Central API missing configuration must not silently switch to LEGACY.");
            }
        }
    }

    private static void testNoSilentCentralFallback() throws Exception {
        BackendModeRouter router = legacyRouter();
        try {
            router.requireCentralOperation();
            throw new AssertionError("LEGACY mode must not fall back to CENTRAL.");
        } catch (CentralApiException ex) {
            if (!"CENTRAL_MODE_DISABLED".equals(ex.getCode()) || !router.isLegacy()) {
                throw new AssertionError("No-silent-fallback guard failed.");
            }
        }
    }

    private static void testExpiredSession() throws Exception {
        OidcSession session = new OidcSession();
        session.update("expired-test-token", null, null, "subject-1",
                Instant.now().minusSeconds(60), java.util.Set.of("INCIDENT_READ"));
        BackendModeRouter router = centralRouter(enabledOidc(), session);
        try {
            router.verifyCentralStartup();
            throw new AssertionError("Expired session must not enable central mode.");
        } catch (CentralApiException ex) {
            if (!"UNAUTHENTICATED".equals(ex.getCode())
                    || router.isCentralOperational()) {
                throw new AssertionError("Expired-session guard failed.");
            }
        }
    }

    private static void testCentralSessionExpiryAfterStartup() throws Exception {
        HttpServer server = server(200);
        server.start();
        try {
            OidcSession session = new OidcSession();
            session.update("synthetic-test-access-token", null, null, "subject-1",
                    Instant.now().plusSeconds(60),
                    java.util.Set.of("READ_ONLY_AUDITOR"));
            BackendModeRouter router = centralRouter(server, enabledOidc(), session);
            router.verifyCentralStartup();
            if (!router.isCentralOperational()) {
                throw new AssertionError("A valid central session was not enabled.");
            }

            session.update("expired-test-token", null, null, "subject-1",
                    Instant.now().minusSeconds(1),
                    java.util.Set.of("READ_ONLY_AUDITOR"));
            try {
                router.requireCentralOperation();
                throw new AssertionError("An expired central session was accepted.");
            } catch (CentralApiException ex) {
                if (!"UNAUTHENTICATED".equals(ex.getCode())
                        || router.isLegacy() || router.isCentralOperational()) {
                    throw new AssertionError("Expired central session did not fail closed.");
                }
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testCentralAuthenticationFailureDoesNotFallback()
            throws Exception {
        HttpServer server = server(401);
        server.start();
        try {
            OidcSession session = new OidcSession();
            session.update("synthetic-invalid-token", null, null, "subject-1",
                    Instant.now().plusSeconds(60),
                    java.util.Set.of("READ_ONLY_AUDITOR"));
            BackendModeRouter router = centralRouter(server, enabledOidc(), session);
            try {
                router.verifyCentralStartup();
                throw new AssertionError("Rejected central authentication was accepted.");
            } catch (CentralApiException expected) {
                if (router.isLegacy() || router.isCentralOperational()
                        || !router.isCentralRequested()) {
                    throw new AssertionError(
                            "Central authentication failure silently changed backend mode.");
                }
            }
            router.markCentralLoggedOut();
            try {
                router.requireCentralOperation();
                throw new AssertionError("Logged-out central mode remained available.");
            } catch (CentralApiException expected) {
                if (router.isLegacy() || !router.isCentralRequested()) {
                    throw new AssertionError("Central logout fell back to legacy mode.");
                }
            }
        } finally {
            server.stop(0);
        }
    }

    private static BackendModeRouter legacyRouter() {
        return new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.LEGACY), null,
                disabledOidc(), new OidcSession());
    }

    private static BackendModeRouter centralRouter(
            OidcDesktopProperties oidcProperties, OidcSession session) {
        return new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                new CentralApiClient(CentralApiProperties.of(
                        true, "http://127.0.0.1:8080", Duration.ofSeconds(1),
                        Duration.ofSeconds(2), Duration.ofSeconds(2), 4096)),
                oidcProperties, session);
    }

    private static BackendModeRouter centralRouter(
            HttpServer server, OidcDesktopProperties oidcProperties,
            OidcSession session) {
        return new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                new CentralApiClient(CentralApiProperties.of(
                        true, "http://127.0.0.1:"
                                + server.getAddress().getPort(),
                        Duration.ofSeconds(1), Duration.ofSeconds(2),
                        Duration.ofSeconds(2), 4096)),
                oidcProperties, session);
    }

    private static OidcDesktopProperties enabledOidc() {
        return new OidcDesktopProperties(
                true, "https://issuer.example.test",
                "https://issuer.example.test/authorize",
                "https://issuer.example.test/token",
                "https://issuer.example.test/jwks", null,
                "desktop-test-client", "cybnexis-api-test-audience",
                "openid profile", "groups", Duration.ofSeconds(30));
    }

    private static OidcDesktopProperties disabledOidc() {
        return new OidcDesktopProperties(
                false, "", "", "", "", null, "", "", "",
                "groups", Duration.ofSeconds(30));
    }

    private static HttpServer server(int responseStatus) throws Exception {
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/me", exchange -> send(exchange,
                responseStatus,
                responseStatus == 200 ? "{}"
                        : "{\"error\":{\"code\":\"UNAUTHORIZED\","
                        + "\"message\":\"Authentication failed.\"}}"));
        return server;
    }

    private static void send(HttpExchange exchange, int status, String body) {
        try {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
