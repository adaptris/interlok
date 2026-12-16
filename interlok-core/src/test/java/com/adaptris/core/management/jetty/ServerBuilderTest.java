package com.adaptris.core.management.jetty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.eclipse.jetty.ee8.nested.ContextHandler.CoreContextHandler;
import org.eclipse.jetty.ee8.webapp.WebAppContext;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ServerBuilderTest {

  @TempDir
  Path temporaryDirectory;

  @Test
  public void testDeployUi() throws Exception {
    Path war = temporaryDirectory.resolve("interlok.war");
    try (OutputStream output = Files.newOutputStream(war);
        ZipOutputStream archive = new ZipOutputStream(output)) {
      addEntry(archive, "WEB-INF/web.xml", "<web-app xmlns=\"http://xmlns.jcp.org/xml/ns/javaee\" version=\"4.0\"></web-app>");
      addEntry(archive, "index.txt", "Interlok UI fixture");
    }

    Server server = new Server();
    ServerConnector connector = new ServerConnector(server);
    connector.setHost("127.0.0.1");
    connector.setPort(0);
    server.addConnector(connector);
    ContextHandlerCollection contexts = new ContextHandlerCollection();
    server.setHandler(contexts);
    try {
      new FromProperties(new Properties()).deployUi(server, contexts, temporaryDirectory.toString());

      assertEquals(1, contexts.getHandlers().size());
      CoreContextHandler core = assertInstanceOf(CoreContextHandler.class, contexts.getHandlers().get(0));
      WebAppContext ui = assertInstanceOf(WebAppContext.class, core.getContextHandler());
      assertEquals("/interlok", ui.getContextPath());
      assertEquals(war.toAbsolutePath().toString(), ui.getWar());
      assertTrue(ui.isExtractWAR());

      server.start();
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create("http://127.0.0.1:" + connector.getLocalPort() + "/interlok/index.txt"))
          .timeout(Duration.ofSeconds(5)).GET().build();
      HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
      assertEquals(200, response.statusCode());
      assertEquals("Interlok UI fixture", response.body());
    } finally {
      server.stop();
      server.destroy();
    }
  }

  @Test
  public void testDeployUiWithoutWar() throws Exception {
    Server server = new Server();
    ContextHandlerCollection contexts = new ContextHandlerCollection();
    server.setHandler(contexts);
    try {
      new FromProperties(new Properties()).deployUi(server, contexts, temporaryDirectory.toString());
      assertTrue(contexts.getHandlers().isEmpty());
    } finally {
      server.destroy();
    }
  }

  private void addEntry(ZipOutputStream archive, String name, String content) throws Exception {
    archive.putNextEntry(new ZipEntry(name));
    archive.write(content.getBytes(StandardCharsets.UTF_8));
    archive.closeEntry();
  }
}
