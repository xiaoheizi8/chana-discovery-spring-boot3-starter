package com.chanacode.spring.boot.starter.discovery;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(ChaNaDiscoveryProperties.class)
@ConditionalOnProperty(prefix = "chana.discovery", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ChaNaDiscoveryAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ChaNaClient chaNaClient(ChaNaDiscoveryProperties properties) {
        log.info("ChaNa Discovery: ChaNaClient HTTP -> {}:{} (http-port: {}, namespace: {})",
                properties.getServerHost(),
                properties.getServerPort(),
                properties.getHttpPort(),
                properties.getNamespace());

        ChaNaClient client = new ChaNaClient(
                properties.getServerHost(),
                properties.getServerPort(),
                properties.getHttpPort()
        );

        Thread connector = new Thread(() -> {
            int attempt = 0;
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    client.connect();
                    log.info("ChaNa Discovery: connected to registry (HTTP)");
                    if (properties.isAutoRegister()) {
                        client.startHeartbeat(properties.getHeartbeatInterval());
                        log.info("ChaNa Discovery: heartbeat every {} ms", properties.getHeartbeatInterval());
                    }
                    return;
                } catch (Exception e) {
                    attempt++;
                    log.warn("ChaNa Discovery: connect to {}:{} failed (attempt {}) — start registry first or wait. retry in 3s: {}",
                            properties.getServerHost(), properties.getHttpPort(), attempt,
                            e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
                    try {
                        Thread.sleep(3000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }, "chana-http-connector");
        connector.setDaemon(true);
        connector.start();

        return client;
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(ChaNaClient.class)
    public ChaNaServiceRegistry chaNaServiceRegistry(ChaNaClient client,
                                                     ChaNaDiscoveryProperties properties) {
        return new ChaNaServiceRegistry(client, properties);
    }

    @Bean
    @ConditionalOnBean(ChaNaServiceRegistry.class)
    public ChaNaServiceApplicationRegistrar chaNaServiceApplicationRegistrar(
            ChaNaClient client,
            ChaNaServiceRegistry registry,
            ApplicationContext applicationContext) {
        return new ChaNaServiceApplicationRegistrar(client, registry, applicationContext);
    }
}
