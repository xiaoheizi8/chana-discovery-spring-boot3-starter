package com.chanacode.spring.boot.starter.discovery;

import lombok.extern.slf4j.Slf4j;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.UUID;

@Slf4j
public class ChaNaServiceRegistry {

    private static ChaNaServiceRegistry singleton;

    private final ChaNaClient client;
    private final ChaNaDiscoveryProperties properties;

    public ChaNaServiceRegistry(ChaNaClient client, ChaNaDiscoveryProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    public static synchronized ChaNaServiceRegistry getInstance(ChaNaClient client, ChaNaDiscoveryProperties properties) {
        if (singleton == null) {
            singleton = new ChaNaServiceRegistry(client, properties);
        }
        return singleton;
    }

    public static ChaNaServiceRegistry getInstance() {
        return singleton;
    }

    public boolean registerService(String serviceName, String version, String group, int weight) {
        try {
            String host = getHostAddress();
            int port = getServerPort();
            
            ChaNaClient.ServiceInstanceInfo instance = new ChaNaClient.ServiceInstanceInfo();
            instance.setInstanceId(generateInstanceId(serviceName, host, port));
            instance.setServiceName(serviceName);
            instance.setHost(host);
            instance.setPort(port);
            instance.setNamespace(properties.getNamespace());
            instance.setGroup(group);
            instance.setWeight(weight);
            instance.setVersion(version);
            instance.setHealthy(true);
            instance.setEnabled(true);
            instance.setLastHeartbeatTime(System.currentTimeMillis());

            boolean success = client.register(instance);

            if (success) {
                log.info("ChaNa Discovery: ====== REGISTERED SUCCESS ======");
                log.info("ChaNa Discovery: Service registered - {} at {}:{} (version={}, group={})",
                        serviceName, host, port, version, group);
            } else {
                log.warn("ChaNa Discovery: register returned false for {}", serviceName);
            }
            return success;
        } catch (Exception e) {
            log.error("ChaNa Discovery: register error for {}", serviceName, e);
            return false;
        }
    }

    public void registerService(Class<?> serviceClass, ChaNaService annotation) {
        String serviceName = annotation.name();
        registerService(serviceName, annotation.version(), annotation.group(), annotation.weight());
    }

    public List<ChaNaClient.ServiceInstanceInfo> discoverService(String serviceName) {
        return discoverService(serviceName, properties.getNamespace());
    }

    public List<ChaNaClient.ServiceInstanceInfo> discoverService(String serviceName, String namespace) {
        try {
            return client.discover(serviceName, namespace);
        } catch (Exception e) {
            log.error("ChaNa Discovery: discover {} @ {}", serviceName, namespace, e);
            return List.of();
        }
    }

    public ChaNaClient getClient() {
        return client;
    }

    public boolean isConnected() {
        return client != null && client.isConnected();
    }

    private String getHostAddress() {
        try {
            InetAddress address = InetAddress.getLocalHost();
            return address.getHostAddress();
        } catch (UnknownHostException e) {
            log.warn("ChaNa Discovery: localhost resolution failed, using 127.0.0.1");
            return "127.0.0.1";
        }
    }

    private int getServerPort() {
        String port = System.getProperty("server.port", "8080");
        try {
            return Integer.parseInt(port);
        } catch (NumberFormatException e) {
            return 8080;
        }
    }

    private String generateInstanceId(String serviceName, String host, int port) {
        return String.format("%s-%s-%d-%s",
                serviceName, host, port,
                UUID.randomUUID().toString().substring(0, 8));
    }
}
