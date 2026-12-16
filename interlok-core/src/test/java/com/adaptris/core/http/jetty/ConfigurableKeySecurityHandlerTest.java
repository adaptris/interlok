package com.adaptris.core.http.jetty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.eclipse.jetty.ee10.servlet.security.ConstraintMapping;
import org.eclipse.jetty.ee10.servlet.security.ConstraintSecurityHandler;
import org.eclipse.jetty.security.Constraint;
import org.eclipse.jetty.security.SecurityHandler;
import org.junit.jupiter.api.Test;

class ConfigurableKeySecurityHandlerTest {

  @Test
  void createSecurityHandler() throws Exception {
    ConfigurableKeySecurityHandler wrapper = new ConfigurableKeySecurityHandler();
    wrapper.setApiKeyHeader("apiKey");
    wrapper.setApiKey("1234");
    wrapper.setPaths(Collections.singletonList("/api/*"));

    SecurityHandler result = wrapper.createSecurityHandler();
    ConstraintSecurityHandler securityHandler =
        assertInstanceOf(ConstraintSecurityHandler.class, result);

    assertInstanceOf(KeyAuthenticator.class, securityHandler.getAuthenticator());
    KeyAuthenticator keyAuthenticator =
        (KeyAuthenticator) securityHandler.getAuthenticator();
    assertEquals(ConfigurableKeySecurityHandler.USERNAME, keyAuthenticator.getUsername());
    assertEquals("apiKey", keyAuthenticator.getHeaderName());

    assertInstanceOf(KeyLoginService.class, securityHandler.getLoginService());

    List<ConstraintMapping> mappings = securityHandler.getConstraintMappings();
    assertEquals(1, mappings.size());

    ConstraintMapping mapping = mappings.get(0);
    assertEquals("/api/*", mapping.getPathSpec());

    Constraint constraint = mapping.getConstraint();
    assertEquals(KeyAuthenticator.AUTH_METHOD, constraint.getName());
    assertEquals(Constraint.Authorization.SPECIFIC_ROLE, constraint.getAuthorization());
    assertTrue(constraint.getRoles().contains(ConfigurableKeySecurityHandler.ROLE_NAME));
  }

}
