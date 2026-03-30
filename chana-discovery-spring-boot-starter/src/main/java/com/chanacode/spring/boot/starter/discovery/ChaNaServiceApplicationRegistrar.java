package com.chanacode.spring.boot.starter.discovery;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;

import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@RequiredArgsConstructor
@Order
class ChaNaServiceApplicationRegistrar implements ApplicationListener<ApplicationReadyEvent> {

    private static final int WAIT_STEP_MS = 500;
    private static final int WAIT_MAX_MS = 60000;

    private final ChaNaClient client;
    private final ChaNaServiceRegistry registry;
    private final ApplicationContext applicationContext;
    private final AtomicBoolean registered = new AtomicBoolean();

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        if (event.getApplicationContext() != this.applicationContext) {
            return;
        }
        if (!registered.compareAndSet(false, true)) {
            return;
        }

        Thread reg = new Thread(() -> {
            waitForConnection();
            runRegistration();
        }, "chana-service-register");
        reg.setDaemon(true);
        reg.start();
    }

    private void waitForConnection() {
        int waited = 0;
        while (waited < WAIT_MAX_MS && !client.isConnected()) {
            try {
                Thread.sleep(WAIT_STEP_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            waited += WAIT_STEP_MS;
            if (waited % 5000 == 0) {
                log.info("ChaNa Discovery: still waiting for registry connection... {} ms", waited);
            }
        }
        if (!client.isConnected()) {
            log.error("ChaNa Discovery: registry still not connected after {} ms, skip @ChaNaService registration", WAIT_MAX_MS);
        }
    }

    private void runRegistration() {
        if (!client.isConnected()) {
            return;
        }

        String[] names = applicationContext.getBeanDefinitionNames();
        int hit = 0;
        for (String beanName : names) {
            Object bean;
            try {
                bean = applicationContext.getBean(beanName);
            } catch (Exception ex) {
                continue;
            }
            Class<?> userType = ClassUtils.getUserClass(bean);
            ChaNaService ann = AnnotationUtils.findAnnotation(userType, ChaNaService.class);
            if (ann == null || !ann.enabled()) {
                continue;
            }
            hit++;
            String svc = StringUtils.hasText(ann.name()) ? ann.name() : userType.getSimpleName();
            log.info("ChaNa Discovery: ====== START REGISTRATION ======");
            log.info("ChaNa Discovery: Service Name: {}", svc);
            log.info("ChaNa Discovery: Service Version: {}", ann.version());
            log.info("ChaNa Discovery: Service Group: {}", ann.group());
            log.info("ChaNa Discovery: Service Weight: {}", ann.weight());
            try {
                registry.registerService(userType, ann);
                log.info("ChaNa Discovery: ====== REGISTRATION SUCCESS ======");
            } catch (Exception ex) {
                log.error("ChaNa Discovery: register failed for bean '{}'", beanName, ex);
            }
        }
        log.info("ChaNa Discovery: @ChaNaService registration done, matched={}", hit);
    }
}
