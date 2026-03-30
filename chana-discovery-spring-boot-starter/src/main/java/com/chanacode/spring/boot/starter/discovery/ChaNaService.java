package com.chanacode.spring.boot.starter.discovery;

import java.lang.annotation.*;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ChaNaService {
    
    String name();
    
    String version() default "1.0.0";
    
    String group() default "DEFAULT_GROUP";
    
    int weight() default 100;
    
    boolean enabled() default true;
    
    String initMethod() default "";
    
    String destroyMethod() default "";
    
    String[] metadata() default {};
}
