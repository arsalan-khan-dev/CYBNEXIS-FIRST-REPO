package com.cybnexis.service.auth;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.interfaces.RSAPublicKey;

@TestConfiguration(proxyBeanMethods = false)
public class OidcTestDecoderConfiguration {

    @Bean
    @Primary
    JwtDecoder isolatedTestJwtDecoder(
            OidcProperties properties,
            OidcSessionCutoffRepository sessionCutoffs) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withPublicKey((RSAPublicKey) OidcTestTokens.SIGNING_KEY.getPublic())
                .build();
        decoder.setJwtValidator(OidcTokenValidators.forIssuerAndAudience(
                properties.getIssuerUri(), properties.getAudience(), sessionCutoffs));
        return decoder;
    }
}
