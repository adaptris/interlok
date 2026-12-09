/*
 * Copyright 2017 Adaptris Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
*/
package com.adaptris.core.management.jetty;

import static com.adaptris.core.management.jetty.JettyServerComponent.DEFAULT_JETTY_PORT;

import java.nio.file.Path;
import java.util.Properties;

import org.eclipse.jetty.deploy.ContextHandlerFactory;
import org.eclipse.jetty.deploy.Deployer;
import org.eclipse.jetty.deploy.DeploymentScanner;
import org.eclipse.jetty.ee10.webapp.WebAppContext;
import org.eclipse.jetty.http.HttpCompliance;
import org.eclipse.jetty.server.*;
import org.eclipse.jetty.server.handler.ContextHandler;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;
import org.eclipse.jetty.server.handler.DefaultHandler;
import org.eclipse.jetty.util.thread.QueuedThreadPool;
import org.eclipse.jetty.util.thread.ThreadPool;

/**
 * Build a jetty server from properties.
 */
final class FromProperties extends ServerBuilder {

  public FromProperties(Properties initialConfig) {
    super(initialConfig);
  }

  @Override
  protected Server build() throws Exception {
    log.trace("Create Server from Properties");
    log.warn("You are starting Jetty without a configuration file. This is NOT suggested for production environments.");
    final Server server = createSimpleServer();

    configureThreadPool(server.getThreadPool());
    server.addConnector(createConnector(server));

    // Setting up handler collection
    final ContextHandlerCollection contextHandlerCollection = new ContextHandlerCollection();
    final Handler.Sequence handlerCollection =
        new Handler.Sequence(contextHandlerCollection, new DefaultHandler());

    server.setHandler(handlerCollection);
    addDeploymentManager(server, contextHandlerCollection);
    return server;
  }

  // Adding monitored webapp directory if specified
  private void addDeploymentManager(final Server server, final ContextHandlerCollection ctx) {
    final String jettyWebappBase = getConfigItem(WEB_SERVER_WEBAPP_URL_CFG_KEY);
    if (jettyWebappBase != null) {
      Deployer deployer = new Deployer() {
        @Override
        public void deploy(ContextHandler context) {
          ctx.addHandler(context);
        }

        @Override
        public void undeploy(ContextHandler context) {
          ctx.removeHandler(context);
        }
      };

      ContextHandlerFactory contextHandlerFactory =
          (environmentServer, environment, path, configFiles, attributes) -> {
            String fileName = path.getFileName().toString();
            if (fileName.toLowerCase().endsWith(".war")) {
              fileName = fileName.substring(0, fileName.length() - 4);
            }

            WebAppContext webAppContext = new WebAppContext();
            webAppContext.setContextPath("/" + fileName);
            webAppContext.setWar(path.toString());
            webAppContext.setExtractWAR(true);
            return webAppContext;
          };

      DeploymentScanner scanner =
          new DeploymentScanner(server, deployer, contextHandlerFactory);
      scanner.addWebappsDirectory(Path.of(jettyWebappBase));
      scanner.setScanInterval(60);
      server.addBean(scanner);
    }
  }

  private Server createSimpleServer() {
    final Server server = new Server();
    // Setting up extra options
    server.setStopAtShutdown(true);
    server.setStopTimeout(5000);
    server.setDumpAfterStart(false);
    server.setDumpBeforeStop(false);
    return server;
  }

  private void configureThreadPool(ThreadPool threadPool) {
    if (threadPool instanceof QueuedThreadPool) {
      QueuedThreadPool qp = (QueuedThreadPool) threadPool;
      qp.setMinThreads(10);
      qp.setMaxThreads(200);
      qp.setDetailedDump(false);
      qp.setIdleTimeout(60000);
    }
  }

  private ServerConnector createConnector(Server server) {
    HttpConfiguration httpConfig = new HttpConfiguration();
    httpConfig.setHttpCompliance(HttpCompliance.RFC2616);
    ServerConnector connector = new ServerConnector(server, -1, -1, new HttpConnectionFactory(configure(httpConfig)));
    connector.setPort(Integer.parseInt(getConfigItem(WEB_SERVER_PORT_CFG_KEY, DEFAULT_JETTY_PORT)));
    return connector;
  }

  private HttpConfiguration configure(final HttpConfiguration httpConfig) {
    httpConfig.setSecureScheme("http");
    httpConfig.setSecurePort(8443);
    httpConfig.setOutputBufferSize(32768);
    httpConfig.setOutputAggregationSize(8192);
    httpConfig.setRequestHeaderSize(8192);
    httpConfig.setResponseHeaderSize(8192);
    httpConfig.setSendDateHeader(true);
    httpConfig.setSendServerVersion(true);
    httpConfig.setHeaderCacheSize(512);
    httpConfig.setMaxErrorDispatches(10);
    // httpConfig.setBlockingTimeout(-1);
    return httpConfig;
  }

}
