package com.adaptris.core.http.jetty;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.HttpURLConnection;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;

import com.adaptris.core.ClosedState;

public class BasicJettyConsumerTest {

  @Test
  public void testStopHandlesInvalidServletPath() {
    JettyMessageConsumer consumer = new JettyMessageConsumer();
    consumer.withPath("{");

    consumer.stop();

    assertSame(ClosedState.getInstance(), consumer.retrieveComponentState());
  }

  @Test
  public void testStoppedServletReturnsNotFound() throws Exception {
    JettyMessageConsumer consumer = new JettyMessageConsumer();
    BasicJettyConsumer.BasicServlet servlet = consumer.new BasicServlet();
    HttpServletRequest request = mock(HttpServletRequest.class);
    HttpServletResponse response = mock(HttpServletResponse.class);

    servlet.service(request, response);

    verify(response).sendError(HttpURLConnection.HTTP_NOT_FOUND, "Not Found");
  }
}

