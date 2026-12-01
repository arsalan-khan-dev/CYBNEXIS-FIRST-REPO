package com.cybnexis.service.config;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionTlsEnvironmentPostProcessorTest {
    private static ProductionTlsTestStores stores;

    @BeforeAll
    static void createTestStores() throws Exception {
        stores = ProductionTlsTestStores.create();
    }

    @Test
    void acceptsProductionMtlsWithCurrentPkcs12IdentityAndTrust() {
        ConfigurableEnvironment environment = productionEnvironment(
                true, "need", stores.keyStore().toUri().toString(),
                stores.trustStore().toUri().toString());

        new ProductionTlsEnvironmentPostProcessor().postProcessEnvironment(
                environment, new SpringApplication());
    }

    @Test
    void rejectsProductionTlsDisableAndOptionalClientAuthentication() {
        assertThatThrownBy(() -> validate(
                productionEnvironment(false, "need",
                        stores.keyStore().toUri().toString(),
                        stores.trustStore().toUri().toString())))
                .hasMessageContaining("server.ssl.enabled must be true");

        assertThatThrownBy(() -> validate(
                productionEnvironment(true, "want",
                        stores.keyStore().toUri().toString(),
                        stores.trustStore().toUri().toString())))
                .hasMessageContaining("server.ssl.client-auth must be 'need'");
    }

    @Test
    void rejectsMissingAndInvalidTrustStoresWithoutPrintingPasswords()
            throws Exception {
        ConfigurableEnvironment missing = productionEnvironment(
                true, "need", stores.keyStore().toUri().toString(), "");
        assertThatThrownBy(() -> validate(missing))
                .hasMessageContaining("server.ssl.trust-store is required")
                .hasMessageNotContaining(ProductionTlsTestStores.PASSWORD);

        Path invalidStore = Files.createTempFile("cybnexis-invalid-trust-", ".p12");
        try {
            Files.writeString(invalidStore, "not a keystore");
            ConfigurableEnvironment invalid = productionEnvironment(
                    true, "need", stores.keyStore().toUri().toString(),
                    invalidStore.toUri().toString());
            assertThatThrownBy(() -> validate(invalid))
                    .hasMessageContaining("server.ssl.trust-store could not be loaded")
                    .hasMessageNotContaining(ProductionTlsTestStores.PASSWORD);
        } finally {
            Files.deleteIfExists(invalidStore);
        }
    }

    @Test
    void rejectsInvalidServerKeyStore() throws Exception {
        Path invalidStore = Files.createTempFile("cybnexis-invalid-key-", ".p12");
        try {
            Files.writeString(invalidStore, "not a keystore");
            ConfigurableEnvironment invalid = productionEnvironment(
                    true, "need", invalidStore.toUri().toString(),
                    stores.trustStore().toUri().toString());
            assertThatThrownBy(() -> validate(invalid))
                    .hasMessageContaining("server.ssl.key-store could not be loaded")
                    .hasMessageNotContaining(ProductionTlsTestStores.PASSWORD);
        } finally {
            Files.deleteIfExists(invalidStore);
        }
    }

    @Test
    void validatesSecureDefaultProductionAndPermitsExplicitDevelopmentProfiles() {
        ConfigurableEnvironment defaultProduction = environment(
                Map.of(
                        "spring.profiles.default", "prod",
                        "server.ssl.enabled", "true",
                        "server.ssl.client-auth", "need",
                        "server.ssl.key-store", stores.keyStore().toUri().toString(),
                        "server.ssl.key-store-password", ProductionTlsTestStores.PASSWORD,
                        "server.ssl.trust-store", stores.trustStore().toUri().toString(),
                        "server.ssl.trust-store-password", ProductionTlsTestStores.PASSWORD));
        defaultProduction.setDefaultProfiles("prod");
        validate(defaultProduction);

        ConfigurableEnvironment development = environment(Map.of(
                "server.ssl.enabled", "false",
                "server.ssl.client-auth", "none"));
        development.setActiveProfiles("dev");
        validate(development);
    }

    private void validate(ConfigurableEnvironment environment) {
        new ProductionTlsEnvironmentPostProcessor().postProcessEnvironment(
                environment, new SpringApplication());
    }

    private ConfigurableEnvironment productionEnvironment(
            boolean enabled, String clientAuth, String keyStore, String trustStore) {
        ConfigurableEnvironment environment = environment(Map.of(
                "server.ssl.enabled", Boolean.toString(enabled),
                "server.ssl.client-auth", clientAuth,
                "server.ssl.key-store", keyStore,
                "server.ssl.key-store-password", ProductionTlsTestStores.PASSWORD,
                "server.ssl.key-store-type", "PKCS12",
                "server.ssl.trust-store", trustStore,
                "server.ssl.trust-store-password", ProductionTlsTestStores.PASSWORD,
                "server.ssl.trust-store-type", "PKCS12"));
        environment.setActiveProfiles("prod");
        return environment;
    }

    private ConfigurableEnvironment environment(Map<String, Object> values) {
        ConfigurableEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(
                new MapPropertySource("test-tls", values));
        return environment;
    }
}
