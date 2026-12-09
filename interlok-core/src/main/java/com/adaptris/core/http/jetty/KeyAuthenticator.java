package com.adaptris.core.http.jetty;

import org.eclipse.jetty.security.AuthenticationState;
import org.eclipse.jetty.security.ServerAuthException;
import org.eclipse.jetty.security.UserIdentity;
import org.eclipse.jetty.security.authentication.LoginAuthenticator;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.Response;
import org.eclipse.jetty.util.Callback;

class KeyAuthenticator extends LoginAuthenticator {

  static final String AUTH_METHOD = "KEY";

  private final String username;
  private final String headerName;

  public KeyAuthenticator(String username, String headerName) {
    this.username = username;
    this.headerName = headerName;
  }

  public String getUsername() {
    return username;
  }

  public String getHeaderName() {
    return headerName;
  }

  @Override
  public String getAuthenticationType() {
    return AUTH_METHOD;
  }

  public String getAuthMethod() {
    return getAuthenticationType();
  }

  @Override
  public AuthenticationState validateRequest(Request request, Response response, Callback callback)
      throws ServerAuthException {
    String password = request.getHeaders().get(getHeaderName());

    if (password == null) {
      password = "";
    }

    if (!isMandatory(request)) {
      return AuthenticationState.defer(this);
    }

    UserIdentity user = login(getUsername(), password, request, response);
    if (user != null) {
      return new LoginAuthenticator.UserAuthenticationSucceeded(getAuthenticationType(), user);
    }

    return AuthenticationState.SEND_FAILURE;
  }

  private boolean isMandatory(Request request) {
    AuthenticationState state = AuthenticationState.getAuthenticationState(request);
    return state == null || state == AuthenticationState.CHALLENGE;
  }

}
