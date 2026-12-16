package com.adaptris.core.http.jetty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.security.Principal;

import javax.security.auth.Subject;

import org.eclipse.jetty.security.AuthenticationState;
import org.eclipse.jetty.security.UserIdentity;
import org.eclipse.jetty.security.authentication.LoginAuthenticator;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.Response;
import org.eclipse.jetty.util.Callback;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class KeyAuthenticatorTest {

  @Test
  void getAuthMethod() {
    KeyAuthenticator authenticator = new KeyAuthenticator("key", "apiKey");
    assertEquals("KEY", authenticator.getAuthMethod());
  }

  @Test
  void validateRequest() throws Exception {
    KeyAuthenticator authenticator = Mockito.spy(new KeyAuthenticator("key", "apiKey"));
    Request request = Mockito.mock(Request.class);
    org.eclipse.jetty.http.HttpFields fields = Mockito.mock(org.eclipse.jetty.http.HttpFields.class);
    Mockito.when(request.getHeaders()).thenReturn(fields);
    Mockito.when(fields.get("apiKey")).thenReturn("1234");
    Response response = Mockito.mock(Response.class);
    Callback callback = Mockito.mock(Callback.class);

    Mockito.doReturn(createDummyUserIdentity())
        .when(authenticator).login("key", "1234", request, response);

    AuthenticationState result =
        authenticator.validateRequest(request, response, callback);

    assertInstanceOf(LoginAuthenticator.UserAuthenticationSucceeded.class, result);
  }

  @Test
  void validateRequestFailed() throws Exception {
    KeyAuthenticator authenticator = Mockito.spy(new KeyAuthenticator("key", "apiKey"));
    Request request = Mockito.mock(Request.class);
    org.eclipse.jetty.http.HttpFields fields = Mockito.mock(org.eclipse.jetty.http.HttpFields.class);
    Mockito.when(request.getHeaders()).thenReturn(fields);
    Mockito.when(fields.get("apiKey")).thenReturn("bad-key");
    Response response = Mockito.mock(Response.class);

    Mockito.doReturn(null)
        .when(authenticator).login("key", "bad-key", request, response);

    AuthenticationState result = authenticator.validateRequest(
        request, response, Mockito.mock(Callback.class));

    assertNotNull(result);
  }

  private UserIdentity createDummyUserIdentity() {
    Subject subject = new Subject();
    Principal principal = () -> "username";
    subject.getPrincipals().add(principal);
    return UserIdentity.from(subject, principal, "role1");
  }

}
