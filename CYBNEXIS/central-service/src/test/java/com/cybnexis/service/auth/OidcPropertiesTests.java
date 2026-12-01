package com.cybnexis.service.auth;

import com.cybnexis.service.config.CentralServiceConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class OidcPropertiesTests {

    @Test
    void enabledOidcRequiresTrustedHttpsConfiguration() {
        new ApplicationContextRunner()
                .withUserConfiguration(CentralServiceConfiguration.class)
                .withPropertyValues(
                        "cybnexis.security.oidc.enabled=true",
                        "cybnexis.security.oidc.issuer-uri=http://issuer.example.test",
                        "cybnexis.security.oidc.jwk-set-uri=https://issuer.example.test/jwks",
                        "cybnexis.security.oidc.audience=cybnexis-api")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void enabledOidcRequiresIssuerJwksAndAudience() {
        new ApplicationContextRunner()
                .withUserConfiguration(CentralServiceConfiguration.class)
                .withPropertyValues("cybnexis.security.oidc.enabled=true")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void validOidcConfigurationBindsSuccessfully() {
        new ApplicationContextRunner()
                .withUserConfiguration(CentralServiceConfiguration.class)
                .withPropertyValues(
                        "cybnexis.security.oidc.enabled=true",
                        "cybnexis.security.oidc.issuer-uri=https://issuer.example.test",
                        "cybnexis.security.oidc.jwk-set-uri=https://issuer.example.test/jwks",
                        "cybnexis.security.oidc.audience=cybnexis-api")
                .run(context -> assertThat(context).hasNotFailed());
    }
}
