package com.cybnexis.service.organization;

import com.cybnexis.service.config.CentralServiceConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class OrganizationConfigurationTests {

    @Test
    void invalidDeploymentConfigurationPreventsStartup() {
        new ApplicationContextRunner()
                .withUserConfiguration(CentralServiceConfiguration.class,
                        OrganizationConfiguration.class)
                .withPropertyValues("cybnexis.deployment.id=invalid deployment")
                .run(context -> assertThat(context).hasFailed());
    }
}
