package com.agent.client.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class ClientConfig {

    private static final Logger log = LoggerFactory.getLogger(ClientConfig.class);

    private String serverHost = "127.0.0.1";
    private int serverPort = 9000;
    private int heartbeatInterval = 15;

    public ClientConfig() {
        loadDefaults();
    }

    public ClientConfig(String propertiesFile) {
        loadDefaults();
        loadFromFile(propertiesFile);
    }

    private void loadDefaults() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("client.properties")) {
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                applyProperties(props);
            }
        } catch (IOException e) {
            log.warn("Could not load client.properties from classpath, using defaults", e);
        }
    }

    private void loadFromFile(String path) {
        try {
            Properties props = new Properties();
            try (InputStream is = ClientConfig.class.getClassLoader().getResourceAsStream(path)) {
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
        if (props.containsKey("server.host")) {
            this.serverHost = props.getProperty("server.host").trim();
        }
        if (props.containsKey("server.port")) {
            this.serverPort = Integer.parseInt(props.getProperty("server.port").trim());
        }
        if (props.containsKey("heartbeat.interval")) {
            this.heartbeatInterval = Integer.parseInt(props.getProperty("heartbeat.interval").trim());
        }
    }

    public String getServerHost() { return serverHost; }
    public void setServerHost(String serverHost) { this.serverHost = serverHost; }

    public int getServerPort() { return serverPort; }
    public void setServerPort(int serverPort) { this.serverPort = serverPort; }

    public int getHeartbeatInterval() { return heartbeatInterval; }
    public void setHeartbeatInterval(int heartbeatInterval) { this.heartbeatInterval = heartbeatInterval; }
}
