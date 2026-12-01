package com.cybnexis.service.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionDatabasePropertiesTests {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsCompleteMysqlConfigurationWithVerifiedRemoteTls() {
        ProductionDatabaseProperties properties = validProperties();

        assertThat(validator.validate(properties)).isEmpty();
    }

    @Test
    void rejectsMissingCredentialsAndUnverifiedRemoteTls() {
        ProductionDatabaseProperties missing = new ProductionDatabaseProperties();
        missing.setUrl("jdbc:mysql://db.example.test:3306/cybnexis?sslMode=VERIFY_IDENTITY");
        missing.setUsername("service");

        ProductionDatabaseProperties unverified = validProperties();
        unverified.setUrl("jdbc:mysql://db.example.test:3306/cybnexis?sslMode=REQUIRED");

        assertThat(validator.validate(missing)).isNotEmpty();
        var violations = validator.validate(unverified);
        assertThat(violations).isNotEmpty();
        assertThat(violations.iterator().next().getMessage())
                .doesNotContain("test-only-secret");
    }

    @Test
    void productionProfileBindsAndValidatesExternalDatabaseSettings() {
        new ApplicationContextRunner()
                .withUserConfiguration(ProductionDatabaseConfiguration.class)
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "cybnexis.database.url=jdbc:mysql://db.example.test:3306/cybnexis"
                                + "?sslMode=VERIFY_IDENTITY",
                        "cybnexis.database.username=cybnexis_service",
                        "cybnexis.database.password=test-only-secret")
                .run(context -> assertThat(context).hasNotFailed());

        new ApplicationContextRunner()
                .withUserConfiguration(ProductionDatabaseConfiguration.class)
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void permitsLoopbackMysqlForControlledProductionInstallations() {
        ProductionDatabaseProperties properties = validProperties();
        properties.setUrl("jdbc:mysql://localhost:3306/cybnexis");

        assertThat(validator.validate(properties)).isEmpty();
    }

    private ProductionDatabaseProperties validProperties() {
        ProductionDatabaseProperties properties = new ProductionDatabaseProperties();
        properties.setUrl(
                "jdbc:mysql://db.example.test:3306/cybnexis?sslMode=VERIFY_IDENTITY");
        properties.setUsername("cybnexis_service");
        properties.setPassword("test-only-secret");
        return properties;
    }
}
