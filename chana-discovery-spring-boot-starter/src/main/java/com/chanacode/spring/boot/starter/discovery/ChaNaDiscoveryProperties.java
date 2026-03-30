package com.chanacode.spring.boot.starter.discovery;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "chana.discovery")
public class ChaNaDiscoveryProperties {

    private String serverHost = "localhost";
    /** 注册中心 Netty 端口，与 chana-registry 的 chana.netty.port 一致 */
    private int serverPort = 9999;
    /** 已弃用：控制台 HTTP 端口仅给人读，不参与 Netty 注册；可保留兼容旧 yml */
    private int httpPort = 9998;
    private int connectTimeout = 5000;
    private int readTimeout = 30000;
    private long heartbeatInterval = 5000;
    private boolean autoRegister = true;
    private String namespace = "default";
    private String group = "DEFAULT_GROUP";
    private int weight = 100;
    private String version = "1.0.0";
    private boolean enabled = true;

    private Refresh refresh = new Refresh();

    @Data
    public static class Refresh {
        private boolean enabled = true;
        private long interval = 30000;
    }
}
