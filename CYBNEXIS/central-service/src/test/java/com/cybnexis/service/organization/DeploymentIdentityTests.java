package com.cybnexis.service.organization;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class DeploymentIdentityTests {

    @Test
    void acceptsValidConfiguredDeploymentId() {
        assertThat(new DeploymentIdentity("org-17.prod").id()).isEqualTo("org-17.prod");
    }

    @Test
    void rejectsMissingOrInvalidDeploymentId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DeploymentIdentity(null));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DeploymentIdentity("org name"));
    }
}
