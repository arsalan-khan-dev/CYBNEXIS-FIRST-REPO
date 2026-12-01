package com.cybnexis.service.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.GeneralSecurityException;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;

final class OidcTestTokens {

    static final String ISSUER = "https://issuer.example.test";
    static final String AUDIENCE = "cybnexis-central-service";
    static final KeyPair SIGNING_KEY = newKeyPair();
    static final KeyPair OTHER_SIGNING_KEY = newKeyPair();

    private OidcTestTokens() {}

    static String valid(List<String> roles) throws JOSEException {
        Instant now = Instant.now();
        return sign(ISSUER, "operator-123", List.of(AUDIENCE),
                now.minusSeconds(5), now.plusSeconds(300), roles, SIGNING_KEY);
    }

    static String sign(String issuer, String subject, List<String> audiences,
                       Instant issuedAt, Instant expiresAt, List<String> roles,
                       KeyPair signingKey) throws JOSEException {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder();
        if (issuer != null) claims.issuer(issuer);
        if (subject != null) claims.subject(subject);
        if (audiences != null) claims.audience(audiences);
        if (issuedAt != null) claims.issueTime(Date.from(issuedAt));
        if (expiresAt != null) claims.expirationTime(Date.from(expiresAt));
        if (roles != null) claims.claim("groups", roles);
        claims.claim("organization_id", "token-org");
        claims.claim("email", "private@example.test");

        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
        jwt.sign(new RSASSASigner((RSAPrivateKey) signingKey.getPrivate()));
        return jwt.serialize();
    }

    private static KeyPair newKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }
}
