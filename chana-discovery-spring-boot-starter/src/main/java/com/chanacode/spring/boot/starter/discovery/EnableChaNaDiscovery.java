package com.chanacode.spring.boot.starter.discovery;

import org.springframework.context.annotation.Import;

import java.lang.annotation.*;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(ChaNaDiscoveryAutoConfiguration.class)
public @interface EnableChaNaDiscovery {
}
