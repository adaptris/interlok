package com.adaptris.core.management.jetty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.eclipse.jetty.deploy.DeploymentScanner;
import org.eclipse.jetty.ee10.webapp.WebAppContext;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;
import org.eclipse.jetty.util.component.Environment;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

import com.adaptris.core.management.Constants;
import com.adaptris.core.management.webserver.JettyServerManager;
import com.adaptris.interlok.junit.scaffolding.BaseCase;
import com.adaptris.interlok.junit.scaffolding.util.PortManager;

public class JettyMgmtComponentTest {

  private static final String JETTY_MGMT_XML = "jetty.mgmt.config.absolute";
  private static final String JETTY_MGMT_XML_RELATIVE = "jetty.mgmt.config.relative";

  private static final Duration MAX_STARTUP_WAIT = Duration.ofSeconds(5);
  private static final Duration STARTUP_POLL = Duration.ofMillis(100);

  @TempDir
  Path temporaryDirectory;

  @Test
  public void testFromProperties_deploysWebappFromConfiguredDirectory() throws Exception {
    Path webappsDirectory = Files.createDirectory(temporaryDirectory.resolve("webapps"));
    Path war = webappsDirectory.resolve("sample.war");
    try (OutputStream output = Files.newOutputStream(war);
        ZipOutputStream archive = new ZipOutputStream(output)) {
      archive.putNextEntry(new ZipEntry("WEB-INF/web.xml"));
      archive.write("<web-app xmlns=\"https://jakarta.ee/xml/ns/jakartaee\" version=\"6.0\"></web-app>"
          .getBytes(java.nio.charset.StandardCharsets.UTF_8));
      archive.closeEntry();
    }

    Properties jettyConfig = new Properties();
    jettyConfig.setProperty(ServerBuilder.WEB_SERVER_PORT_CFG_KEY, "0");
    jettyConfig.setProperty(ServerBuilder.WEB_SERVER_WEBAPP_URL_CFG_KEY, webappsDirectory.toString());
    Server server = new FromProperties(jettyConfig).build();
    try {
      DeploymentScanner scanner = server.getBeans(DeploymentScanner.class).iterator().next();
      assertEquals(java.util.Collections.singletonList(webappsDirectory), scanner.getWebappsDirectories());
      assertEquals(60, scanner.getScanInterval());
      Environment.ensure("interlok-test-ee10", WebAppContext.class);
      scanner.configureEnvironment("interlok-test-ee10");

      server.start();

      ContextHandlerCollection contexts = server.getContainedBeans(ContextHandlerCollection.class).iterator().next();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL)
          .until(() -> contexts.getContextPaths().contains("/sample"));
      WebAppContext deployed = contexts.getHandlers().stream()
          .filter(WebAppContext.class::isInstance)
          .map(WebAppContext.class::cast)
          .filter(context -> "/sample".equals(context.getContextPath()))
          .findFirst()
          .orElseThrow();
      assertEquals(war.toFile().getCanonicalPath(), new File(deployed.getWar()).getCanonicalPath());
      assertTrue(deployed.isExtractWAR());

      Files.delete(war);
      scanner.scan();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL)
          .until(() -> !contexts.getContextPaths().contains("/sample"));
    } finally {
      server.stop();
      server.destroy();
    }
  }

  @Test
  public void testFromProperties() throws Exception {
    JettyServerComponent jetty = new JettyServerComponent();
    int portForServer = PortManager.nextUnusedPort(18080);
    try {
      Properties jettyConfig = new Properties();
      jettyConfig.setProperty(ServerBuilder.WEB_SERVER_PORT_CFG_KEY, String.valueOf(portForServer));
      jetty.init(jettyConfig);
      jetty.start();
      Thread.sleep(250);
      final JettyServerManager mgr = JettyServerManager.getInstance();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL).until(() -> mgr.isStarted());
    } finally {
      stopAndDestroy(jetty);
      PortManager.release(portForServer);
    }
  }

  @Test
  public void testFromProperties_withWebappurl() throws Exception {
    JettyServerComponent jetty = new JettyServerComponent();
    int portForServer = PortManager.nextUnusedPort(18080);
    try {
      Properties jettyConfig = new Properties();
      jettyConfig.setProperty(ServerBuilder.WEB_SERVER_PORT_CFG_KEY, String.valueOf(portForServer));
      jettyConfig.setProperty(ServerBuilder.WEB_SERVER_WEBAPP_URL_CFG_KEY, "./webapps");
      jetty.init(jettyConfig);
      jetty.start();
      Thread.sleep(250);
      final JettyServerManager mgr = JettyServerManager.getInstance();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL).until(() -> mgr.isStarted());
    } finally {
      stopAndDestroy(jetty);
      PortManager.release(portForServer);
    }
  }

  @Test
  public void testFromXml_Relative() throws Exception {
    JettyServerComponent jetty = new JettyServerComponent();
    String xmlFile = BaseCase.PROPERTIES.getProperty(JETTY_MGMT_XML_RELATIVE);
    int portForServer = PortManager.nextUnusedPort(18080);
    try {
      Properties jettyConfig = new Properties();
      jettyConfig.setProperty("jetty.http.port", String.valueOf(portForServer));
      jettyConfig.setProperty(ServerBuilder.WEB_SERVER_CONFIG_FILE_NAME_CGF_KEY, xmlFile);
      jetty.init(jettyConfig);
      jetty.start();
      Thread.sleep(250);
      final JettyServerManager mgr = JettyServerManager.getInstance();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL).until(() -> mgr.isStarted());
    } finally {
      stopAndDestroy(jetty);
      PortManager.release(portForServer);
    }
  }

  @Test
  public void testFromXml() throws Exception {
    JettyServerComponent jetty = new JettyServerComponent();
    String xmlFile = BaseCase.PROPERTIES.getProperty(JETTY_MGMT_XML);
    int portForServer = PortManager.nextUnusedPort(18080);
    try {
      Properties jettyConfig = new Properties();
      jettyConfig.setProperty("jetty.http.port", String.valueOf(portForServer));
      jettyConfig.setProperty(ServerBuilder.WEB_SERVER_CONFIG_FILE_NAME_CGF_KEY, xmlFile);
      jetty.init(jettyConfig);
      jetty.start();
      Thread.sleep(250);
      final JettyServerManager mgr = JettyServerManager.getInstance();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL).until(() -> mgr.isStarted());
    } finally {
      stopAndDestroy(jetty);
      PortManager.release(portForServer);
    }
  }

  @Test
  public void testFailsafe() throws Exception {
    JettyServerComponent jetty = new JettyServerComponent();
    int portForServer = PortManager.nextUnusedPort(18080);
    try {
      Properties jettyConfig = new Properties();
      jettyConfig.setProperty(Constants.CFG_JMX_LOCAL_ADAPTER_UID, "service:jmx:jmxmp://localhost:5555");
      jettyConfig.setProperty(Constants.BOOTSTRAP_PROPERTIES_RESOURCE_KEY, "bootstrap.properties");
      jettyConfig.setProperty("jetty.http.port", String.valueOf(portForServer));
      jetty.init(jettyConfig);
      jetty.start();
      Thread.sleep(250);
      final JettyServerManager mgr = JettyServerManager.getInstance();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL).until(() -> mgr.isStarted());
    } finally {
      stopAndDestroy(jetty);
      PortManager.release(portForServer);
    }
  }

  @Test
  public void testFailsafe_WithOverrideDescriptor() throws Exception {
    JettyServerComponent jetty = new JettyServerComponent();
    int portForServer = PortManager.nextUnusedPort(18080);
    try {
      Properties jettyConfig = new Properties();
      jettyConfig.setProperty("jetty.http.port", String.valueOf(portForServer));
      jettyConfig.put("jetty.deploy.defaultsDescriptorPath",
          getClass().getClassLoader().getResource(JettyServerManager.DEFAULT_DESCRIPTOR_XML).toString());
      jetty.init(jettyConfig);
      jetty.start();
      Thread.sleep(250);
      final JettyServerManager mgr = JettyServerManager.getInstance();
      Awaitility.await().atMost(MAX_STARTUP_WAIT).with().pollInterval(STARTUP_POLL).until(() -> mgr.isStarted());
    } finally {
      stopAndDestroy(jetty);
      PortManager.release(portForServer);
    }
  }

  private void stopAndDestroy(JettyServerComponent c) {
    try {
      if (c != null) {
        c.stop();
        c.destroy();
      }
    } catch (Exception e) {
    }
  }

}
