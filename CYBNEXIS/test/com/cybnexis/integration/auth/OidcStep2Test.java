package com.cybnexis.integration.auth;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import java.net.http.HttpResponse.BodyHandler;
import java.net.http.HttpResponse.PushPromiseHandler;

public final class OidcStep2Test {

    private OidcStep2Test() {}

    public static void main(String[] args) throws Exception {
        testPkce();
        testOidcDisabled();
        testCallbackStateValidation();
        testAuthorizationCodePkceLogin();
        testDiscoveryIssuerMismatchRejected();
        testAuthorizationRejectsInvalidState();
        testAuthorizationCancellation();
        testAuthorizationTimeout();
        testTokenExchangeFailureDoesNotExposeResponse();
        testTokenSessionExpiry();
        testExpiredSessionRefreshesBeforeApiUse();
        testFailedRefreshClearsSession();
        testLogoutCannotBeUndoneByInFlightRefresh();
        testInvalidSessionRejected();
        testLogoutClearsSession();
        testLogoutWithoutRevocationEndpointIsUnconfirmed();
        testCentralRoleMapping();
        testBrowserLaunchFallbackAndSafety();
        System.out.println("Desktop OIDC/PKCE tests passed (18 cases).");
    }

    private static void testPkce() {
        PkceChallenge first = PkceChallenge.generate();
        PkceChallenge second = PkceChallenge.generate();
        if (!PkceChallenge.verify(first.verifier(), first.challenge())
                || first.verifier().equals(second.verifier())
                || first.challenge().equals(second.challenge())) {
            throw new AssertionError("PKCE generation or verification failed.");
        }
    }

    private static void testOidcDisabled() {
        OidcDesktopProperties properties = new OidcDesktopProperties(
                false, "", "", "", "", null, "", "", "",
                "groups", Duration.ofSeconds(3));
        if (properties.enabled()) {
            throw new AssertionError("OIDC must remain disabled by default.");
        }
    }

    private static void testCallbackStateValidation() throws Exception {
        try (OidcCallbackServer callback = OidcCallbackServer.start()) {
            URI suffixUri = URI.create(callback.getRedirectUri()
                    + "/unexpected?code=ignored&state=expected-state");
            HttpResponse<String> suffixResponse = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(suffixUri).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            URI methodUri = URI.create(callback.getRedirectUri()
                    + "?code=ignored&state=expected-state");
            HttpResponse<String> methodResponse = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(methodUri)
                            .POST(HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (suffixResponse.statusCode() != 404
                    || methodResponse.statusCode() != 405) {
                throw new AssertionError(
                        "OIDC callback accepted a non-exact path or method.");
            }
        }

        try (OidcCallbackServer callback = OidcCallbackServer.start()) {
            URI uri = URI.create(callback.getRedirectUri()
                    + "?code=test-code&state=expected-state");
            HttpResponse<String> response = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(uri).GET()
                            .timeout(Duration.ofSeconds(2)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new AssertionError("OIDC callback response failed.");
            }
            var parameters = callback.awaitCallback(
                    "expected-state", Duration.ofSeconds(2));
            if (!"test-code".equals(parameters.get("code"))) {
                throw new AssertionError("OIDC callback code was not retained.");
            }
        }

        try (OidcCallbackServer callback = OidcCallbackServer.start()) {
            URI uri = URI.create(callback.getRedirectUri()
                    + "?code=test-code&state=wrong-state");
            HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(uri).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            try {
                callback.awaitCallback("expected-state", Duration.ofSeconds(2));
                throw new AssertionError("OIDC callback accepted an invalid state.");
            } catch (IllegalStateException expected) {
                // Correct fail-closed callback behavior.
            }
        }
    }

    private static void testAuthorizationCodePkceLogin() throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(false);
        OidcAuthorizationClient authorizationClient = new OidcAuthorizationClient(
                enabledProperties(), provider, provider::completeAuthorization);
        OidcSession session = authorizationClient.authorize();
        if (!session.isAuthenticated()
                || !"test-subject".equals(session.getSubject())
                || !session.getRoles().contains("READ_ONLY_AUDITOR")
                || !session.getExpiresAt().isBefore(Instant.now().plusSeconds(400))
                || !provider.authorizationInitiated.get()
                || !provider.discoveryValidated.get()
                || !provider.tokenExchangeValidated.get()) {
            throw new AssertionError(
                    "Authorization Code + PKCE did not produce the expected in-memory session.");
        }
        if (provider.exchangedRequestBody.contains("client_secret")) {
            throw new AssertionError("The public desktop client sent a client secret.");
        }
        OidcSession desktopSession = new OidcSession();
        desktopSession.replaceWith(session);
        if (!desktopSession.isAuthenticated()
                || !session.getAccessToken().equals(desktopSession.getAccessToken())) {
            throw new AssertionError("The authenticated session was not transferred in memory.");
        }
    }

    private static void testDiscoveryIssuerMismatchRejected() throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(false);
        provider.discoveryIssuerMismatch = true;
        AtomicBoolean browserOpened = new AtomicBoolean();
        OidcAuthorizationClient authorizationClient = new OidcAuthorizationClient(
                enabledProperties(), provider, ignored -> browserOpened.set(true));
        try {
            authorizationClient.authorize();
            throw new AssertionError("OIDC discovery issuer mismatch was accepted.");
        } catch (IOException expected) {
            if (browserOpened.get()) {
                throw new AssertionError(
                        "The browser opened before OIDC discovery validation.");
            }
        }
    }

    private static void testAuthorizationRejectsInvalidState() throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(false);
        provider.sendWrongState = true;
        OidcAuthorizationClient authorizationClient = new OidcAuthorizationClient(
                enabledProperties(), provider, provider::completeAuthorization);
        try {
            authorizationClient.authorize();
            throw new AssertionError("Authorization accepted a mismatched state.");
        } catch (IllegalStateException expected) {
            if (provider.tokenExchangeValidated.get()) {
                throw new AssertionError(
                        "Token exchange occurred after callback state validation failed.");
            }
        }
    }

    private static void testAuthorizationTimeout() throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(false);
        OidcDesktopProperties properties = new OidcDesktopProperties(
                true, "https://issuer.example.test",
                "https://issuer.example.test/authorize",
                "https://issuer.example.test/token",
                "https://issuer.example.test/jwks", null,
                "desktop-test-client", "central-api-test-audience",
                "openid profile", "groups", Duration.ofMillis(50));
        OidcAuthorizationClient authorizationClient =
                new OidcAuthorizationClient(properties, provider, ignored -> {});
        try {
            authorizationClient.authorize();
            throw new AssertionError("Authorization without a callback did not time out.");
        } catch (IOException expected) {
            if (provider.tokenExchangeValidated.get()) {
                throw new AssertionError("Token exchange occurred after callback timeout.");
            }
        }
    }

    private static void testAuthorizationCancellation() throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(false);
        provider.sendAuthorizationError = true;
        OidcAuthorizationClient authorizationClient = new OidcAuthorizationClient(
                enabledProperties(), provider, provider::completeAuthorization);
        try {
            authorizationClient.authorize();
            throw new AssertionError("Provider cancellation returned an authenticated session.");
        } catch (IllegalStateException expected) {
            if (provider.tokenExchangeValidated.get()) {
                throw new AssertionError("Token exchange occurred after provider cancellation.");
            }
        }
    }

    private static void testTokenExchangeFailureDoesNotExposeResponse()
            throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(true);
        OidcAuthorizationClient authorizationClient = new OidcAuthorizationClient(
                enabledProperties(), provider, provider::completeAuthorization);
        try {
            authorizationClient.authorize();
            throw new AssertionError("Failed token exchange returned a session.");
        } catch (IOException expected) {
            if (expected.getMessage().contains("provider-secret-marker")) {
                throw new AssertionError("Token endpoint response leaked into an error.");
            }
        }
    }

    private static void testTokenSessionExpiry() {
        OidcSession session = new OidcSession();
        session.update("access", null, null, "subject",
                Instant.now().minusSeconds(1), Set.of("SECURITY_ANALYST"));
        if (!session.isExpired(Instant.now()) || session.isAuthenticated()) {
            throw new AssertionError("Expired token session was not rejected.");
        }
        session.update("access", null, null, "subject",
                Instant.now().plusSeconds(300), Set.of("SECURITY_ANALYST"));
        if (session.isExpired(Instant.now()) || !session.isAuthenticated()) {
            throw new AssertionError("Valid token session was rejected.");
        }
    }

    private static void testExpiredSessionRefreshesBeforeApiUse() throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(false);
        OidcSession session = new OidcSession();
        session.update("expired-access-token", "synthetic-refresh-token",
                "synthetic-id-token", "test-subject",
                Instant.now().minusSeconds(1), Set.of("READ_ONLY_AUDITOR"));
        OidcAuthorizationClient authorizationClient =
                new OidcAuthorizationClient(enabledProperties(), provider);

        String accessToken = new OidcAccessTokenProvider(
                session, authorizationClient).get();
        if (!"synthetic-refreshed-access-token".equals(accessToken)
                || !"synthetic-rotated-refresh-token".equals(
                        session.getRefreshToken())
                || !session.isAuthenticated()
                || !provider.refreshTokenExchangeValidated.get()) {
            throw new AssertionError(
                    "Expired central session did not refresh before API use.");
        }
    }

    private static void testFailedRefreshClearsSession() throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(true);
        OidcSession session = new OidcSession();
        session.update("expired-access-token", "synthetic-refresh-token",
                "synthetic-id-token", "test-subject",
                Instant.now().minusSeconds(1), Set.of());
        OidcAccessTokenProvider tokenProvider = new OidcAccessTokenProvider(
                session, new OidcAuthorizationClient(enabledProperties(), provider));
        try {
            tokenProvider.get();
            throw new AssertionError("Failed OIDC refresh returned an access token.");
        } catch (IllegalStateException expected) {
            if (session.isAuthenticated() || session.getRefreshToken() != null
                    || session.getAccessToken() != null) {
                throw new AssertionError(
                        "Failed OIDC refresh did not clear the local token session.");
            }
        }
    }

    private static void testLogoutCannotBeUndoneByInFlightRefresh()
            throws Exception {
        FakeProviderHttpClient provider = new FakeProviderHttpClient(false);
        provider.refreshStarted = new CountDownLatch(1);
        provider.releaseRefresh = new CountDownLatch(1);
        OidcSession session = new OidcSession();
        session.update("expired-access-token", "synthetic-refresh-token",
                "synthetic-id-token", "test-subject",
                Instant.now().minusSeconds(1), Set.of());
        OidcAccessTokenProvider tokenProvider = new OidcAccessTokenProvider(
                session, new OidcAuthorizationClient(enabledProperties(), provider));
        FutureTask<String> refresh = new FutureTask<>(tokenProvider::get);
        Thread refreshThread = new Thread(refresh, "oidc-refresh-race-test");
        refreshThread.start();
        if (!provider.refreshStarted.await(3, TimeUnit.SECONDS)) {
            throw new AssertionError("OIDC refresh request did not start.");
        }
        session.clear();
        provider.releaseRefresh.countDown();
        try {
            refresh.get(3, TimeUnit.SECONDS);
            throw new AssertionError("An in-flight refresh restored a logged-out session.");
        } catch (ExecutionException expected) {
            if (session.getAccessToken() != null
                    || session.getRefreshToken() != null
                    || session.isAuthenticated()) {
                throw new AssertionError(
                        "Logout did not win the concurrent refresh race.");
            }
        }
    }

    private static void testInvalidSessionRejected() {
        OidcSession session = new OidcSession();
        try {
            session.update("", null, null, "subject",
                    Instant.now().plusSeconds(60), Set.of());
            throw new AssertionError("An empty access token created a session.");
        } catch (IllegalArgumentException expected) {
            if (session.isAuthenticated()) {
                throw new AssertionError("Invalid session was treated as authenticated.");
            }
        }
        try {
            new OidcSession().replaceWith(session);
            throw new AssertionError("An empty session replaced the current session.");
        } catch (IllegalArgumentException expected) {
            // Correct fail-closed session behavior.
        }
    }

    private static void testLogoutClearsSession() {
        OidcSession session = new OidcSession();
        session.update("access", "refresh", "id", "subject",
                Instant.now().plusSeconds(300), Set.of("PLATFORM_ADMIN"));
        session.clear();
        if (session.isAuthenticated()
                || session.getAccessToken() != null
                || session.getRefreshToken() != null
                || session.getIdToken() != null) {
            throw new AssertionError("Logout did not clear the memory session.");
        }
    }

    private static void testLogoutWithoutRevocationEndpointIsUnconfirmed()
            throws Exception {
        OidcSession session = new OidcSession();
        session.update("access", "refresh", "id", "subject",
                Instant.now().plusSeconds(300), Set.of("PLATFORM_ADMIN"));
        OidcAuthorizationClient authorizationClient =
                new OidcAuthorizationClient(
                        enabledProperties(), new FakeProviderHttpClient(false));
        if (authorizationClient.logout(session) || session.isAuthenticated()
                || session.getRefreshToken() != null) {
            throw new AssertionError(
                    "Logout claimed provider revocation without a configured endpoint.");
        }
    }

    private static void testCentralRoleMapping() {
        var roles = DesktopCentralRoleMapper.mapCentralRoles(Set.of(
                "PLATFORM_ADMIN", "SECURITY_ANALYST", "UNKNOWN"));
        if (!roles.contains("ADMIN") || !roles.contains("ANALYST")
                || roles.size() != 2) {
            throw new AssertionError("Central role mapping failed.");
        }
        if (!DesktopCentralRoleMapper.canUseDesktopAdmin(
                Set.of("PLATFORM_ADMIN"))) {
            throw new AssertionError("Central admin mapping failed.");
        }
    }

    private static OidcDesktopProperties enabledProperties() {
        return new OidcDesktopProperties(
                true, "https://issuer.example.test",
                "https://issuer.example.test/authorize",
                "https://issuer.example.test/token",
                "https://issuer.example.test/jwks", null,
                "desktop-test-client", "central-api-test-audience",
                "openid profile", "groups", Duration.ofSeconds(3));
    }

    private static final class FakeProviderHttpClient extends HttpClient {
        private final boolean tokenEndpointFailure;
        private final KeyPair signingKey;
        private final AtomicBoolean authorizationInitiated = new AtomicBoolean();
        private final AtomicBoolean discoveryValidated = new AtomicBoolean();
        private final AtomicBoolean tokenExchangeValidated = new AtomicBoolean();
        private final AtomicBoolean refreshTokenExchangeValidated = new AtomicBoolean();
        private boolean discoveryIssuerMismatch;
        private boolean sendWrongState;
        private boolean sendAuthorizationError;
        private String nonce;
        private String challenge;
        private String redirectUri;
        private String exchangedRequestBody = "";
        private CountDownLatch refreshStarted;
        private CountDownLatch releaseRefresh;

        private FakeProviderHttpClient(boolean tokenEndpointFailure)
                throws Exception {
            this.tokenEndpointFailure = tokenEndpointFailure;
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            signingKey = generator.generateKeyPair();
        }

        private void completeAuthorization(URI uri) {
            try {
                Map<String, String> query = parseForm(uri.getRawQuery());
                if (!"code".equals(query.get("response_type"))
                        || !"S256".equals(query.get("code_challenge_method"))
                        || !"desktop-test-client".equals(query.get("client_id"))
                        || !"central-api-test-audience".equals(query.get("audience"))
                        || query.containsKey("client_secret")) {
                    throw new AssertionError(
                            "Authorization request was not a public PKCE request.");
                }
                authorizationInitiated.set(true);
                nonce = query.get("nonce");
                challenge = query.get("code_challenge");
                redirectUri = query.get("redirect_uri");
                String stateValue = sendWrongState
                        ? "wrong-state" : query.get("state");
                URI callback = sendAuthorizationError
                        ? URI.create(redirectUri + "?error=access_denied&state=" + stateValue)
                        : URI.create(redirectUri + "?code=test-code&state=" + stateValue);
                HttpResponse<String> callbackResponse = HttpClient.newHttpClient().send(
                        HttpRequest.newBuilder(callback).GET()
                                .timeout(Duration.ofSeconds(5)).build(),
                        HttpResponse.BodyHandlers.ofString());
                if (callbackResponse.statusCode() != 200) {
                    throw new AssertionError("Loopback callback did not accept the test response.");
                }
            } catch (Exception ex) {
                throw new IllegalStateException("Test-only browser flow failed.", ex);
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> HttpResponse<T> send(HttpRequest request, BodyHandler<T> handler)
                throws IOException {
            String body;
            int status = 200;
            if (request.uri().getPath().equals(
                    "/.well-known/openid-configuration")) {
                String issuer = discoveryIssuerMismatch
                        ? "https://different-issuer.example.test"
                        : "https://issuer.example.test";
                body = "{\"issuer\":\"" + issuer + "\","
                        + "\"authorization_endpoint\":\"https://issuer.example.test/authorize\","
                        + "\"token_endpoint\":\"https://issuer.example.test/token\","
                        + "\"jwks_uri\":\"https://issuer.example.test/jwks\","
                        + "\"response_types_supported\":[\"code\"],"
                        + "\"code_challenge_methods_supported\":[\"S256\"]}";
                discoveryValidated.set(!discoveryIssuerMismatch);
            } else if (request.uri().getPath().equals("/token")) {
                exchangedRequestBody = readBody(request);
                Map<String, String> form = parseForm(exchangedRequestBody);
                if ("refresh_token".equals(form.get("grant_type"))) {
                    if (refreshStarted != null) {
                        refreshStarted.countDown();
                        try {
                            if (!releaseRefresh.await(3, TimeUnit.SECONDS)) {
                                throw new IOException(
                                        "Test refresh was not released.");
                            }
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            throw new IOException(
                                    "Test refresh was interrupted.", ex);
                        }
                    }
                    refreshTokenExchangeValidated.set(
                            "synthetic-refresh-token".equals(form.get("refresh_token"))
                                    && "desktop-test-client".equals(form.get("client_id"))
                                    && !form.containsKey("client_secret"));
                    if (tokenEndpointFailure) {
                        status = 400;
                        body = "{\"error\":\"invalid_grant\","
                                + "\"description\":\"provider-secret-marker\"}";
                    } else {
                        body = "{\"access_token\":\"synthetic-refreshed-access-token\","
                                + "\"refresh_token\":\"synthetic-rotated-refresh-token\","
                                + "\"token_type\":\"Bearer\",\"expires_in\":300}";
                    }
                } else {
                tokenExchangeValidated.set(
                        "authorization_code".equals(form.get("grant_type"))
                        && "test-code".equals(form.get("code"))
                        && redirectUri.equals(form.get("redirect_uri"))
                        && PkceChallenge.verify(form.get("code_verifier"), challenge)
                        && !form.containsKey("client_secret"));
                if (tokenEndpointFailure) {
                    status = 400;
                    body = "{\"error\":\"invalid_grant\","
                            + "\"description\":\"provider-secret-marker\"}";
                } else {
                    if (!tokenExchangeValidated.get()) {
                        throw new IOException(
                                "Test-only PKCE token exchange validation failed.");
                    }
                    body = "{\"access_token\":\"synthetic-test-access-token\","
                            + "\"refresh_token\":\"synthetic-test-refresh-token\","
                            + "\"token_type\":\"Bearer\",\"expires_in\":300,"
                            + "\"id_token\":\"" + createIdToken(nonce) + "\"}";
                }
                }
            } else if (request.uri().getPath().equals("/jwks")) {
                body = jwks();
            } else {
                throw new IOException("Unexpected test-only OIDC endpoint.");
            }
            Object responseBody = request.uri().getPath().equals(
                    "/.well-known/openid-configuration")
                    ? new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8))
                    : body;
            return (HttpResponse<T>) new TestHttpResponse<>(
                    request, status, (T) responseBody);
        }

        @Override public Optional<CookieHandler> cookieHandler() { return Optional.empty(); }
        @Override public Optional<Duration> connectTimeout() { return Optional.of(Duration.ofSeconds(1)); }
        @Override public Redirect followRedirects() { return Redirect.NEVER; }
        @Override public Optional<ProxySelector> proxy() { return Optional.empty(); }
        @Override public SSLContext sslContext() { return null; }
        @Override public SSLParameters sslParameters() { return new SSLParameters(); }
        @Override public Optional<Authenticator> authenticator() { return Optional.empty(); }
        @Override public Version version() { return Version.HTTP_1_1; }
        @Override public Optional<java.util.concurrent.Executor> executor() { return Optional.empty(); }
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(
                HttpRequest request, BodyHandler<T> handler) {
            return CompletableFuture.failedFuture(
                    new UnsupportedOperationException("Async test requests are not used."));
        }
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(
                HttpRequest request, BodyHandler<T> handler,
                PushPromiseHandler<T> pushPromiseHandler) {
            return CompletableFuture.failedFuture(
                    new UnsupportedOperationException("Async test requests are not used."));
        }

        private String createIdToken(String tokenNonce) throws IOException {
            try {
                String header = base64Url("{\"alg\":\"RS256\",\"kid\":\"test-key\"}");
                String payload = base64Url("{\"iss\":\"https://issuer.example.test\","
                        + "\"aud\":\"desktop-test-client\","
                        + "\"sub\":\"test-subject\",\"nonce\":\"" + tokenNonce + "\","
                        + "\"exp\":" + Instant.now().plusSeconds(900).getEpochSecond() + ","
                        + "\"groups\":[\"READ_ONLY_AUDITOR\"]}");
                String unsigned = header + "." + payload;
                Signature signature = Signature.getInstance("SHA256withRSA");
                signature.initSign(signingKey.getPrivate());
                signature.update(unsigned.getBytes(StandardCharsets.US_ASCII));
                return unsigned + "."
                        + Base64.getUrlEncoder().withoutPadding()
                                .encodeToString(signature.sign());
            } catch (GeneralSecurityException ex) {
                throw new IOException("Test-only ID token could not be signed.", ex);
            }
        }

        private String jwks() {
            RSAPublicKey publicKey = (RSAPublicKey) signingKey.getPublic();
            return "{\"keys\":[{\"kty\":\"RSA\",\"kid\":\"test-key\","
                    + "\"n\":\"" + base64Url(publicKey.getModulus().toByteArray())
                    + "\",\"e\":\"" + base64Url(publicKey.getPublicExponent().toByteArray())
                    + "\"}]}";
        }

        private static String base64Url(String value) {
            return base64Url(value.getBytes(StandardCharsets.UTF_8));
        }

        private static String base64Url(byte[] value) {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
        }

        private static String readBody(HttpRequest request) throws IOException {
            if (request.bodyPublisher().isEmpty()) return "";
            CompletableFuture<String> result = new CompletableFuture<>();
            request.bodyPublisher().get().subscribe(new Flow.Subscriber<>() {
                private final StringBuilder body = new StringBuilder();

                @Override public void onSubscribe(Flow.Subscription subscription) {
                    subscription.request(Long.MAX_VALUE);
                }
                @Override public void onNext(java.nio.ByteBuffer item) {
                    byte[] bytes = new byte[item.remaining()];
                    item.get(bytes);
                    body.append(new String(bytes, StandardCharsets.UTF_8));
                }
                @Override public void onError(Throwable throwable) {
                    result.completeExceptionally(throwable);
                }
                @Override public void onComplete() { result.complete(body.toString()); }
            });
            try {
                return result.get(2, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Exception ex) {
                throw new IOException("Test-only token request body was unavailable.", ex);
            }
        }

        private static Map<String, String> parseForm(String raw) {
            Map<String, String> values = new LinkedHashMap<>();
            if (raw == null || raw.isBlank()) return values;
            for (String pair : raw.split("&")) {
                String[] parts = pair.split("=", 2);
                values.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                        parts.length == 1 ? ""
                                : URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
            return values;
        }
    }

    private static void testBrowserLaunchFallbackAndSafety() {
        URI httpsAuth = URI.create("https://127.0.0.1:8443/realms/cybnexis/protocol/openid-connect/auth?client_id=cybnexis-desktop");
        URI httpUnsafe = URI.create("http://127.0.0.1:8080/realms/cybnexis/protocol/openid-connect/auth");
        try {
            OidcAuthorizationClient.openSystemBrowser(
                    httpUnsafe, uri -> {}, uri -> {});
            throw new AssertionError("Non-HTTPS OIDC authorization URI must be rejected.");
        } catch (IllegalStateException expected) {
            // Expected fail-closed HTTPS enforcement.
        }

        AtomicBoolean fallbackUsed = new AtomicBoolean(false);
        OidcAuthorizationClient.openSystemBrowser(
                httpsAuth,
                uri -> { throw new IOException("Desktop.browse unavailable"); },
                uri -> fallbackUsed.set(httpsAuth.equals(uri)));
        if (!fallbackUsed.get()) {
            throw new AssertionError("Fallback browser launcher was not invoked when Desktop.browse failed.");
        }

        try {
            OidcAuthorizationClient.openSystemBrowser(
                    httpsAuth,
                    uri -> { throw new IOException("Primary failed"); },
                    uri -> { throw new IOException("Fallback failed"); });
            throw new AssertionError("Double failure must throw IllegalStateException.");
        } catch (IllegalStateException expected) {
            // Expected explicit error instead of silent failure.
        }
    }

    private record TestHttpResponse<T>(HttpRequest request, int statusCode, T body)
            implements HttpResponse<T> {
        @Override public Optional<HttpResponse<T>> previousResponse() { return Optional.empty(); }
        @Override public HttpHeaders headers() {
            return HttpHeaders.of(Map.of("content-type", List.of("application/json")),
                    (name, value) -> true);
        }
        @Override public Optional<javax.net.ssl.SSLSession> sslSession() { return Optional.empty(); }
        @Override public URI uri() { return request.uri(); }
        @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    }
}
