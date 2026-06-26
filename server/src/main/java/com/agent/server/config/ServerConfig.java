package com.agent.server.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class ServerConfig {

    private static final Logger log = LoggerFactory.getLogger(ServerConfig.class);

    private int tcpPort = 9000;
    private int httpPort = 8080;
    private String esHost = "localhost";
    private int esPort = 9200;
    private String esUsername = "";
    private String esPassword = "";
    private int bossThreads = 1;
    private int workerThreads = 0;
    private int heartbeatTimeoutSeconds = 30;

    public ServerConfig() {
        loadDefaults();
    }

    public ServerConfig(String propertiesFile) {
        loadDefaults();
        loadFromFile(propertiesFile);
    }

    private void loadDefaults() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("server.properties")) {
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                applyProperties(props);
            }
        } catch (IOException e) {
            log.warn("Could not load server.properties from classpath, using defaults", e);
        }
    }

    private void loadFromFile(String path) {
        try {
            Properties props = new Properties();
            try (InputStream is = ServerConfig.class.getClassLoader().getResourceAsStream(path)) {
                if (is != null) {
                    props.load(is);
                }
            }
            applyProperties(props);
        } catch (Exception e) {
            log.warn("Could not load properties from {}", path, e);
        }
    }

    private void applyProperties(Properties props) {
        if (props.containsKey("tcp.port")) {
            this.tcpPort = Integer.parseInt(props.getProperty("tcp.port").trim());
        }
        if (props.containsKey("http.port")) {
            this.httpPort = Integer.parseInt(props.getProperty("http.port").trim());
        }
        if (props.containsKey("es.host")) {
            this.esHost = props.getProperty("es.host").trim();
        }
        if (props.containsKey("es.port")) {
            this.esPort = Integer.parseInt(props.getProperty("es.port").trim());
        }
        if (props.containsKey("es.username")) {
            this.esUsername = props.getProperty("es.username").trim();
        }
        if (props.containsKey("es.password")) {
            this.esPassword = props.getProperty("es.password").trim();
        }
        if (props.containsKey("boss.threads")) {
            this.bossThreads = Integer.parseInt(props.getProperty("boss.threads").trim());
        }
        if (props.containsKey("worker.threads")) {
            this.workerThreads = Integer.parseInt(props.getProperty("worker.threads").trim());
        }
        if (props.containsKey("heartbeat.timeout")) {
            this.heartbeatTimeoutSeconds = Integer.parseInt(props.getProperty("heartbeat.timeout").trim());
        }
    }

    public int getTcpPort() { return tcpPort; }
    public void setTcpPort(int tcpPort) { this.tcpPort = tcpPort; }

    public int getHttpPort() { return httpPort; }
    public void setHttpPort(int httpPort) { this.httpPort = httpPort; }

    public String getEsHost() { return esHost; }
    public void setEsHost(String esHost) { this.esHost = esHost; }

    public int getEsPort() { return esPort; }
    public void setEsPort(int esPort) { this.esPort = esPort; }

    public String getEsUsername() { return esUsername; }
    public void setEsUsername(String esUsername) { this.esUsername = esUsername; }

    public String getEsPassword() { return esPassword; }
    public void setEsPassword(String esPassword) { this.esPassword = esPassword; }

    public int getBossThreads() { return bossThreads; }
    public void setBossThreads(int bossThreads) { this.bossThreads = bossThreads; }

    public int getWorkerThreads() { return workerThreads; }
    public void setWorkerThreads(int workerThreads) { this.workerThreads = workerThreads; }

    public int getHeartbeatTimeoutSeconds() { return heartbeatTimeoutSeconds; }
    public void setHeartbeatTimeoutSeconds(int heartbeatTimeoutSeconds) { this.heartbeatTimeoutSeconds = heartbeatTimeoutSeconds; }
}
