package com.demo.spring.circular;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.stereotype.Component;

/**
 * 专题 2：三级缓存解决循环依赖（特地为 ServiceA 增加 AOP 切面，演示为何必须有三级缓存）
 * 推荐条件断点（条件：beanName.equals("serviceA") || beanName.equals("serviceB")）：
 *   1. DefaultSingletonBeanRegistry#addSingletonFactory          -> A 实例化后放入三级缓存
 *   2. DefaultSingletonBeanRegistry#getSingleton(String, boolean)-> B 注入 A 时触发三级缓存升二级缓存
 *   3. AbstractAutoProxyCreator#getEarlyBeanReference            -> 三级缓存回调提前生成 A 的 AOP 代理
 *   4. AbstractAutoProxyCreator#postProcessAfterInitialization   -> 观察 earlyProxyReferences 防止重复代理
 */
public class CircularDependencyDemo {

    public static void main(String[] args) {
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(AppConfig.class);

        ServiceA serviceA = context.getBean(ServiceA.class);
        ServiceB serviceB = context.getBean(ServiceB.class);

        System.out.println("容器中 ServiceA 类型: " + serviceA.getClass().getName());
        System.out.println("ServiceB 持有的 ServiceA 类型: " + serviceB.getServiceA().getClass().getName());
        System.out.println("两者是否为同一个代理对象引用: " + (serviceA == serviceB.getServiceA()));

        serviceA.sayHello();
        context.close();
    }

    @Configuration
    @ComponentScan(basePackageClasses = CircularDependencyDemo.class)
    @EnableAspectJAutoProxy
    static class AppConfig {
    }

    @Component("serviceA")
    static class ServiceA {
        @Autowired
        private ServiceB serviceB;

        public void sayHello() {
            System.out.println("[ServiceA] 调用 ServiceB -> " + serviceB.ping());
        }
    }

    @Component("serviceB")
    static class ServiceB {
        @Autowired
        private ServiceA serviceA;

        public ServiceA getServiceA() {
            return serviceA;
        }

        public String ping() {
            return "pong from ServiceB";
        }
    }

    @Aspect
    @Component
    static class ServiceAAspect {
        @Before("execution(* *..ServiceA.sayHello(..))")
        public void beforeSayHello() {
            System.out.println("[★ AOP 切面] 拦截 ServiceA.sayHello()，验证循环依赖下的代理生效");
        }
    }
}

