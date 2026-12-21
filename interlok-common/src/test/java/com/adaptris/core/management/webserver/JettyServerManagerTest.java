package com.adaptris.core.management.webserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;

import jakarta.servlet.http.HttpServlet;

import org.eclipse.jetty.server.Handler;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;
import org.eclipse.jetty.server.handler.DefaultHandler;
import org.eclipse.jetty.security.SecurityHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.ee10.webapp.WebAppContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

@SuppressWarnings("deprecation")
public class JettyServerManagerTest {
  
  @Test
  @SuppressWarnings("removal")
  public void testWebServerManagementUtil() {
    ServerManager mgr = WebServerManagementUtil.getServerManager();
    assertNotNull(mgr);
    JettyServerManager jmgr = JettyServerManager.getInstance();
    assertSame(mgr, jmgr);
  }
  
  @Test
  public void testIsStarted() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server s1 = JettyServerBuilder.build();
    Server s2 = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(s1);
      manager.addServer(s1);
      assertTrue(manager.isStarted());
      manager.addServer(s2);
      assertFalse(manager.isStarted());
      JettyServerBuilder.start(s2);
      assertTrue(manager.isStarted());
      manager.removeServer(s1);
      manager.removeServer(s2);
      assertFalse(manager.isStarted());
    } finally {
      JettyServerBuilder.destroy(s1);
      JettyServerBuilder.destroy(s2);
    }    
  }

  @Test
  public void testRemoveServer() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server s1 = JettyServerBuilder.build();
    Server s2 = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(s1);
      manager.addServer(s1);
      // Servers are started hopefully
      assertTrue(manager.isStarted());
      manager.removeServer(s2);
      manager.removeServer(s1);
      // No Servers left;
      assertFalse(manager.isStarted());
    } finally {
      JettyServerBuilder.destroy(s1);
    }
  }
  
  @Test
  public void testAddServer() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(server);
      manager.addServer(server);
      // Servers are started hopefully
      assertTrue(manager.isStarted());
      manager.removeServer(server);
      // No Servers left;
      assertFalse(manager.isStarted());
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testAddServer_WithKey(TestInfo info) throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(server);

      manager.addServer(info.getDisplayName(), server);
      assertTrue(manager.isStarted());
      manager.removeServer(info.getDisplayName());
      assertFalse(manager.isStarted());
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testAddServlet(TestInfo info) throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(server);

      manager.addServer(info.getDisplayName(), server);
      DummyServlet jettyServlet = new DummyServlet();
      String uri = "/" + info.getDisplayName();
      HashMap<String, Object> properties = createProperties(uri, () -> JettyServerManager.defaultSecurityStub()); 
      manager.addServlet(jettyServlet, properties);
      manager.startDeployment(uri);
      manager.stopDeployment(uri);
      manager.removeDeployment(uri);
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testAddServlet_WithKey(TestInfo info) throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(server);

      String uri = "/" + info.getDisplayName();
      String key = info.getDisplayName();
      
      manager.addServer(key, server);
      DummyServlet jettyServlet = new DummyServlet();
      
      HashMap<String, Object> properties = createProperties(uri, null);
      manager.addServlet(key, jettyServlet, properties);
      manager.startDeployment(key, uri);
      manager.stopDeployment(key,uri);
      manager.removeDeployment(key, uri);
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testAddServletToDirectContextHandlerCollection() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = new Server();
    ContextHandlerCollection contexts = new ContextHandlerCollection();
    server.setHandler(contexts);
    manager.addServer("direct", server);
    try {
      server.start();
      manager.addServlet("direct", new DummyServlet(), createProperties("/direct", null));

      assertSame(contexts, server.getHandler());
      assertTrue(contexts.getHandlers().stream().anyMatch(handler ->
          handler instanceof WebAppContext && "/".equals(((WebAppContext) handler).getContextPath())));
    } finally {
      server.stop();
      server.destroy();
    }
  }

  @Test
  public void testAddServletToFirstNestedContextHandlerCollection() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = new Server();
    DefaultHandler precedingHandler = new DefaultHandler();
    ContextHandlerCollection first = new ContextHandlerCollection();
    ContextHandlerCollection second = new ContextHandlerCollection();
    Handler.Sequence nested = new Handler.Sequence(precedingHandler, first);
    Handler.Sequence handlers = new Handler.Sequence(nested, second);
    server.setHandler(handlers);
    manager.addServer("nested", server);
    try {
      server.start();
      manager.addServlet("nested", new DummyServlet(), createProperties("/nested", null));

      assertSame(handlers, server.getHandler());
      assertEquals(List.of(nested, second), handlers.getHandlers());
      assertSame(precedingHandler, nested.getHandlers().get(0));
      assertEquals(1, first.getHandlers().size());
      assertTrue(first.getHandlers().get(0) instanceof WebAppContext);
      assertEquals("/", ((WebAppContext) first.getHandlers().get(0)).getContextPath());
      assertTrue(second.getHandlers().isEmpty());
    } finally {
      server.stop();
      server.destroy();
    }
  }

  @Test
  public void testAddServletWithoutContextHandlerCollection() throws Exception {
    for (Handler initial : new Handler[] {null, new DefaultHandler(), new Handler.Sequence(new DefaultHandler())}) {
      JettyServerManager manager = new JettyServerManager();
      Server server = new Server();
      server.setHandler(initial);
      manager.addServer("no-collection", server);
      try {
        server.start();
        assertThrows(IllegalStateException.class,
            () -> manager.addServlet("no-collection", new DummyServlet(), createProperties("/fallback", null)));
        assertSame(initial, server.getHandler());
      } finally {
        server.stop();
        server.destroy();
      }
    }
  }

  @Test
  public void testFindRootContextReplacesHandlerWithoutContextCollection() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = new Server();
    server.setHandler(new DefaultHandler());
    try {
      Method findRootContext = JettyServerManager.class.getDeclaredMethod("findRootContext", Server.class, boolean.class);
      findRootContext.setAccessible(true);
      WebAppContext root = (WebAppContext) findRootContext.invoke(manager, server, true);

      assertSame(root, server.getHandler());
      assertEquals("/", root.getContextPath());
    } finally {
      server.destroy();
    }
  }

  @Test
  public void testRootContextLookupRejectsNonRootWebapp() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    WebAppContext nonRoot = new WebAppContext();
    nonRoot.setContextPath("/application");
    Method rootContextFromHandler = JettyServerManager.class.getDeclaredMethod("rootContextFromHandler", Handler.class);
    rootContextFromHandler.setAccessible(true);

    assertNull(rootContextFromHandler.invoke(manager, nonRoot));
  }

  @Test
  public void testStartDeploymentRestartsStoppedRootContext() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    String serverId = "restart-root";
    String path = "/restart";
    try {
      JettyServerBuilder.start(server);
      manager.addServer(serverId, server);
      manager.addServlet(serverId, new DummyServlet(), createProperties(path, null));
      WebAppContext root = server.getContainedBeans(WebAppContext.class).iterator().next();

      root.stop();
      assertFalse(root.isStarted());
      manager.startDeployment(serverId, path);
      assertTrue(root.isStarted());
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testUnmappedRequestReturnsNotFound() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    String serverId = "unmapped-request";
    try {
      JettyServerBuilder.start(server);
      manager.addServer(serverId, server);
      manager.addServlet(serverId, new DummyServlet(), createProperties("/mapped", null));
      int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create("http://127.0.0.1:" + port + "/unmapped"))
          .timeout(Duration.ofSeconds(5))
          .GET()
          .build();

      HttpResponse<Void> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding());
      assertEquals(404, response.statusCode());
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testRemoveDeploymentStopsStartedServletHolder() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    String serverId = "remove-holder";
    String path = "/remove-holder";
    ServletHolder holder = new ServletHolder("registered", new DummyServlet());
    try {
      JettyServerBuilder.start(server);
      manager.addServer(serverId, server);
      manager.addServlet(serverId, holder, createProperties(path, null));
      assertTrue(holder.isStarted());
      WebAppContext root = server.getContainedBeans(WebAppContext.class).iterator().next();

      manager.removeDeployment(serverId, new ServletHolder("different-name", new DummyServlet()), path);

      assertFalse(holder.isStarted());
      assertTrue(java.util.Arrays.stream(root.getServletHandler().getServletMappings())
          .noneMatch(mapping -> java.util.Arrays.asList(mapping.getPathSpecs()).contains(path)));
      assertTrue(java.util.Arrays.stream(root.getServletHandler().getServlets()).noneMatch(servlet -> servlet == holder));
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testRemoveDeploymentMatchesHolderByName() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    String serverId = "remove-holder-by-name";
    ServletHolder installed = new ServletHolder("registered", new DummyServlet());
    ServletHolder removalReference = new ServletHolder("registered", new DummyServlet());
    try {
      JettyServerBuilder.start(server);
      manager.addServer(serverId, server);
      manager.addServlet(serverId, installed, createProperties("/installed", null));
      assertTrue(installed.isStarted());

      manager.removeDeployment(serverId, removalReference, "/not-the-mapping");

      assertFalse(installed.isStarted());
      assertTrue(java.util.Arrays.stream(server.getContainedBeans(WebAppContext.class).iterator().next()
          .getServletHandler().getServlets()).noneMatch(servlet -> servlet == installed));
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testRemoveDeploymentMatchesHolderByEquality() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    String serverId = "remove-holder-by-equality";
    ServletHolder installed = new ServletHolder("registered", new DummyServlet());
    ServletHolder removalReference = new EqualServletHolder("different-name");
    try {
      JettyServerBuilder.start(server);
      manager.addServer(serverId, server);
      manager.addServlet(serverId, installed, createProperties("/installed", null));
      assertTrue(installed.isStarted());

      manager.removeDeployment(serverId, removalReference, "/not-the-mapping");

      assertFalse(installed.isStarted());
      assertTrue(java.util.Arrays.stream(server.getContainedBeans(WebAppContext.class).iterator().next()
          .getServletHandler().getServlets()).noneMatch(servlet -> servlet == installed));
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }

  @Test
  public void testRemoveDeploymentRecursesThroughSecurityHandler() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = new Server();
    ContextHandlerCollection contexts = new ContextHandlerCollection();
    WebAppContext target = new WebAppContext();
    target.setContextPath("/remove-context");
    contexts.addHandler(target);
    SecurityHandler security = JettyServerManager.defaultSecurityStub();
    security.setHandler(contexts);
    server.setHandler(security);
    String serverId = "security-context";
    try {
      server.start();
      manager.addServer(serverId, server);

      manager.removeDeployment("/remove-context");

      assertTrue(contexts.getHandlers().isEmpty());
      assertFalse(target.isStarted());
    } finally {
      server.stop();
      server.destroy();
    }
  }

  @Test
  public void testAddServletReportsUnavailableContextCause() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = mock(Server.class);
    WebAppContext root = mock(WebAppContext.class);
    Throwable cause = new IllegalStateException("startup failure");
    when(server.getHandler()).thenReturn(root);
    when(root.getContextPath()).thenReturn("/");
    when(root.isStarted()).thenReturn(true);
    when(root.isAvailable()).thenReturn(false);
    when(root.getUnavailableException()).thenReturn(cause);
    manager.addServer("unavailable", server);

    Exception thrown = assertThrows(Exception.class,
        () -> manager.addServlet("unavailable", new DummyServlet(), createProperties("/test", null)));
    assertEquals("Jetty root WebAppContext is unavailable", thrown.getMessage());
    assertSame(cause, thrown.getCause());
  }

  @Test
  public void testAddServletReportsContextDidNotStart() throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = mock(Server.class);
    WebAppContext root = mock(WebAppContext.class);
    when(server.getHandler()).thenReturn(root);
    when(root.getContextPath()).thenReturn("/");
    when(root.isStarted()).thenReturn(false);
    manager.addServer("not-started", server);

    Exception thrown = assertThrows(Exception.class,
        () -> manager.addServlet("not-started", new DummyServlet(), createProperties("/test", null)));
    assertEquals("Jetty root WebAppContext did not start", thrown.getMessage());
    assertNull(thrown.getCause());
    verify(root).start();
  }

  @Test
  public void testFindDefaultDescriptorXml() throws Exception {
    ClassLoader parent = JettyServerManager.class.getClassLoader();
    URL fallback = parent.getResource(JettyServerManager.DEFAULT_DESCRIPTOR_XML);
    assertNotNull(fallback);
    URL override = new URL("file:/test/jetty-webdefault.xml");

    assertEquals(override, findDescriptorWithResources(override, fallback));
    assertEquals(fallback, findDescriptorWithResources(null, fallback));
    assertNull(findDescriptorWithResources(null, null));
  }

  private URL findDescriptorWithResources(URL override, URL fallback) throws Exception {
    String managerName = JettyServerManager.class.getName();
    String classResource = managerName.replace('.', '/') + ".class";
    ClassLoader parent = JettyServerManager.class.getClassLoader();
    ClassLoader loader = new ClassLoader(parent) {
      @Override
      protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!managerName.equals(name)) {
          return super.loadClass(name, resolve);
        }
        synchronized (getClassLoadingLock(name)) {
          Class<?> loaded = findLoadedClass(name);
          if (loaded == null) {
            try (InputStream input = parent.getResourceAsStream(classResource)) {
              if (input == null) {
                throw new ClassNotFoundException(name);
              }
              byte[] bytes = input.readAllBytes();
              loaded = defineClass(name, bytes, 0, bytes.length);
            } catch (java.io.IOException e) {
              throw new ClassNotFoundException(name, e);
            }
          }
          if (resolve) {
            resolveClass(loaded);
          }
          return loaded;
        }
      }

      @Override
      public URL getResource(String name) {
        if ("jetty-webdefault.xml".equals(name)) {
          return override;
        }
        if (JettyServerManager.DEFAULT_DESCRIPTOR_XML.equals(name)) {
          return fallback;
        }
        return super.getResource(name);
      }
    };
    Class<?> managerClass = loader.loadClass(managerName);
    Object manager = managerClass.getMethod("getInstance").invoke(null);
    Method lookup = managerClass.getDeclaredMethod("findDefaultDescriptorXML");
    lookup.setAccessible(true);
    return (URL) lookup.invoke(manager);
  }
  
  @Test
  public void testRemoveDeployment_NotYetAdded(TestInfo info) throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(server);
      String uri = "/" + info.getDisplayName();
      String key = info.getDisplayName();
      ServletHolder jettyServlet = new ServletHolder( new DummyServlet());
      
      manager.addServer(key, server);
      // This is coverage for trying to find the WebappContext
      manager.stopDeployment(uri);
      manager.removeDeployment(uri);
      manager.removeDeployment(jettyServlet, uri);
      
      manager.stopDeployment(key, uri);
      manager.removeDeployment(key, uri);
      manager.removeDeployment(key, jettyServlet, uri);
      
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }
  
  @Test
  public void testDeploymentOperations_NotYetStarted(TestInfo info) throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      String uri = "/" + info.getDisplayName();
      String key = info.getDisplayName();
      
      manager.addServer(key, server);
      
      manager.startDeployment(uri);
      manager.stopDeployment(uri);
      manager.removeDeployment(uri);
            
      manager.startDeployment(key, uri);
      manager.stopDeployment(key, uri);
      manager.removeDeployment(key, uri);
      
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }
  
  @Test
  public void testAddServletHolder(TestInfo info) throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(server);

      manager.addServer(info.getDisplayName(), server);
      ServletHolder jettyServlet = new ServletHolder( new DummyServlet());
      String uri = "/" + info.getDisplayName();
      
      HashMap<String, Object> properties = createProperties(uri, () -> JettyServerManager.defaultSecurityStub()); 
      manager.addServlet(jettyServlet, properties);
      manager.startDeployment(uri);
      manager.stopDeployment(uri);
      manager.removeDeployment(jettyServlet, uri);
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }
  
  @Test
  public void testAddServletHolder_WithKey(TestInfo info) throws Exception {
    JettyServerManager manager = new JettyServerManager();
    Server server = JettyServerBuilder.build();
    try {
      JettyServerBuilder.start(server);

      String key = info.getDisplayName();
      String uri = "/" + info.getDisplayName();

      manager.addServer(key, server);
      ServletHolder jettyServlet = new ServletHolder( new DummyServlet());
      
      HashMap<String, Object> properties = createProperties(uri, () -> JettyServerManager.defaultSecurityStub()); 
      manager.addServlet(key, jettyServlet, properties);
      manager.startDeployment(key, uri);
      manager.stopDeployment(key, uri);
      manager.removeDeployment(key, jettyServlet, uri);
    } finally {
      JettyServerBuilder.destroy(server);
    }
  }
  
  private HashMap<String, Object> createProperties(String path, SecurityHandlerWrapper security) {
    HashMap<String, Object> result = new HashMap<>();
    result.put(JettyServerManager.CONTEXT_PATH, path);
    result.put(JettyServerManager.SECURITY_CONSTRAINTS, security);
    return result;
  }


  private class DummyServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
  }

  private class EqualServletHolder extends ServletHolder {
    EqualServletHolder(String name) {
      super(name, new DummyServlet());
    }

    @Override
    public boolean equals(Object other) {
      return other instanceof ServletHolder;
    }

    @Override
    public int hashCode() {
      return 1;
    }
  }
}
