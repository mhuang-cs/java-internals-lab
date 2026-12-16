package com.demo.spring.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.stereotype.Component;

/**
 * 专题 3：AOP 代理选择策略（JDK vs CGLIB）与拦截器责任链执行
 * 推荐断点：
 *   1. AbstractAutoProxyCreator#wrapIfNecessary       -> 查找匹配当前 Bean 的 Advisors
 *   2. DefaultAopProxyFactory#createAopProxy          -> 观察有接口走 JDK、无接口走 CGLIB 的分支判断
 *   3. JdkDynamicAopProxy#invoke                      -> JDK 代理执行入口
 *   4. CglibAopProxy.DynamicAdvisedInterceptor#intercept -> CGLIB 代理执行入口
 *   5. ReflectiveMethodInvocation#proceed             -> 观察 @Around / @Before / @AfterReturning 责任链递归调用
 */
public class AopProxyDebugDemo {

    public static void main(String[] args) {
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(AppConfig.class);

        // 1. 有接口 -> 默认生成 JDK 动态代理
        OrderService orderService = context.getBean(OrderService.class);
        System.out.println("OrderService 实际代理类: " + orderService.getClass().getName());
        orderService.createOrder("MacBook Pro");

        System.out.println("----------------------------------------");

        // 2. 无接口 -> 自动生成 CGLIB 动态代理
        StockService stockService = context.getBean(StockService.class);
        System.out.println("StockService 实际代理类: " + stockService.getClass().getName());
        stockService.deduct("SKU-001", 2);

        context.close();
    }

    @Configuration
    @ComponentScan(basePackageClasses = AopProxyDebugDemo.class)
    @EnableAspectJAutoProxy // 默认 proxyTargetClass = false，可改为 true 对比强制 CGLIB
    static class AppConfig {
    }

    interface OrderService {
        String createOrder(String item);
    }

    @Component
    static class OrderServiceImpl implements OrderService {
        @Override
        public String createOrder(String item) {
            System.out.println("[目标方法] OrderServiceImpl.createOrder -> " + item);
            return "ORDER-1001";
        }
    }

    @Component
    static class StockService {
        public void deduct(String sku, int count) {
            System.out.println("[目标方法] StockService.deduct -> " + sku + " x" + count);
        }
    }

    @Aspect
    @Component
    static class LogAspect {
        @Around("execution(* *..OrderService.createOrder(..)) || execution(* *..StockService.deduct(..))")
        public Object around(ProceedingJoinPoint pjp) throws Throwable {
            System.out.println("[AOP @Around - 前] " + pjp.getSignature().getName());
            Object result = pjp.proceed();
            System.out.println("[AOP @Around - 后] 返回值 = " + result);
            return result;
        }

        @Before("execution(* *..OrderService.createOrder(..))")
        public void before() {
            System.out.println("[AOP @Before] 参数校验");
        }

        @AfterReturning(pointcut = "execution(* *..OrderService.createOrder(..))", returning = "ret")
        public void afterReturning(Object ret) {
            System.out.println("[AOP @AfterReturning] 记录订单号: " + ret);
        }
    }
}
