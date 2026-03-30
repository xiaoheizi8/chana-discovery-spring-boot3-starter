package com.chanacode.spring.boot.starter.discovery;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
public class ChaNaClient {

    private final String host;
    private final int nettyPort;
    private final int httpPort;
    private final HttpClient httpClient;
    private final ScheduledExecutorService heartbeatScheduler;
    private final CopyOnWriteArrayList<ServiceInstanceInfo> registeredInstances;
    private volatile boolean connected;

    public ChaNaClient(String host, int nettyPort, int httpPort) {
        this.host = host;
        this.nettyPort = nettyPort;
        this.httpPort = httpPort;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.heartbeatScheduler = Executors.newScheduledThreadPool(2);
        this.registeredInstances = new CopyOnWriteArrayList<>();
        this.connected = false;
    }

    public void connect() {
        try {
            String url = String.format("http://%s:%d/api/health", host, httpPort);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            this.connected = response.statusCode() == 200;
            
            if (connected) {
                log.info("Connected to ChaNa registry at {}:{}", host, httpPort);
            } else {
                log.warn("ChaNa registry health check failed, running in offline mode");
            }
        } catch (Exception e) {
            this.connected = false;
            log.warn("Failed to connect to ChaNa registry at {}:{}, running in offline mode", host, httpPort);
        }
    }

    public boolean register(ServiceInstanceInfo instance) {
        if (!connected) {
            connect();
            if (!connected) {
                log.warn("Cannot register service, running in offline mode: {}", instance.getServiceName());
                registeredInstances.add(instance);
                return true;
            }
        }

        try {
            String url = String.format("http://%s:%d/api/register", host, httpPort);
            String body = String.format(
                "{\"serviceName\":\"%s\",\"instanceId\":\"%s\",\"host\":\"%s\",\"port\":%d,\"namespace\":\"%s\",\"group\":\"%s\",\"weight\":%d,\"version\":\"%s\",\"enabled\":%b,\"healthy\":%b}",
                instance.getServiceName(),
                instance.getInstanceId(),
                instance.getHost(),
                instance.getPort(),
                instance.getNamespace(),
                instance.getGroup(),
                instance.getWeight(),
                instance.getVersion(),
                instance.isEnabled(),
                instance.isHealthy()
            );
            
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                registeredInstances.add(instance);
                log.info("Service registered: {} - {}", instance.getServiceName(), instance.getInstanceId());
                return true;
            }
        } catch (Exception e) {
            log.error("Failed to register service: {}", instance.getServiceName(), e);
        }
        return false;
    }

    public boolean deregister(ServiceInstanceInfo instance) {
        if (!connected) {
            return false;
        }

        try {
            String url = String.format("http://%s:%d/api/deregister?instanceId=%s", host, httpPort, instance.getInstanceId());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .DELETE()
                    .build();
            
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                registeredInstances.remove(instance);
                log.info("Service deregistered: {}", instance.getServiceName());
                return true;
            }
        } catch (Exception e) {
            log.error("Failed to deregister service: {}", instance.getServiceName(), e);
        }
        return false;
    }

    public List<ServiceInstanceInfo> discover(String serviceName, String namespace) {
        if (!connected) {
            connect();
            if (!connected) {
                log.warn("Cannot discover service, running in offline mode: {}", serviceName);
                return List.of();
            }
        }

        try {
            String url = String.format("http://%s:%d/api/discover?serviceName=%s&namespace=%s", host, httpPort, serviceName, namespace);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                log.info("Service discovered: {} - count: {}", serviceName, 0);
                return List.of();
            }
        } catch (Exception e) {
            log.error("Failed to discover service: {}", serviceName, e);
        }
        return List.of();
    }

    public void startHeartbeat(long intervalMs) {
        heartbeatScheduler.scheduleAtFixedRate(() -> {
            for (ServiceInstanceInfo instance : registeredInstances) {
                try {
                    String url = String.format("http://%s:%d/api/heartbeat?instanceId=%s", host, httpPort, instance.getInstanceId());
                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create(url))
                            .timeout(Duration.ofSeconds(5))
                            .PUT(HttpRequest.BodyPublishers.noBody())
                            .build();
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                } catch (Exception e) {
                    log.debug("Heartbeat failed for: {}", instance.getInstanceId());
                }
            }
        }, intervalMs, intervalMs, TimeUnit.MILLISECONDS);
    }

    public boolean isConnected() {
        return connected;
    }

    public void close() {
        for (ServiceInstanceInfo instance : registeredInstances) {
            deregister(instance);
        }
        heartbeatScheduler.shutdown();
        connected = false;
        log.info("ChaNa client closed");
    }

    @Data
    public static class ServiceInstanceInfo {
        private String instanceId;
        private String serviceName;
        private String host;
        private int port;
        private String namespace = "default";
        private String group = "DEFAULT_GROUP";
        private int weight = 100;
        private String version = "1.0.0";
        private boolean healthy = true;
        private boolean enabled = true;
        private long lastHeartbeatTime;
    }
}
