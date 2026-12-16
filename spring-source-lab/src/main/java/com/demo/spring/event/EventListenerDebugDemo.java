package com.demo.spring.event;

import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 专题 5：Spring 事件发布与监听源码（接口式监听器 vs @EventListener 适配器）
 * 推荐断点：
 *   1. AbstractApplicationContext#registerListeners            -> 注册实现 ApplicationListener 接口的监听器
 *   2. EventListenerMethodProcessor#afterSingletonsInstantiated-> 扫描 @EventListener 并包装为 ApplicationListenerMethodAdapter
 *   3. AbstractApplicationContext#publishEvent                 -> 事件发布入口
 *   4. SimpleApplicationEventMulticaster#multicastEvent        -> 匹配泛型监听器并遍历回调 invokeListener
 */
public class EventListenerDebugDemo {

    public static void main(String[] args) {
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(AppConfig.class);

        System.out.println("====== 发布自定义事件 OrderCreatedEvent ======");
        context.publishEvent(new OrderCreatedEvent(context, "ORD-2026-8888"));

        context.close();
    }

    @Configuration
    @ComponentScan(basePackageClasses = EventListenerDebugDemo.class)
    static class AppConfig {
    }

    /**
     * 自定义领域事件
     */
    static class OrderCreatedEvent extends ApplicationEvent {
        private final String orderNo;

        public OrderCreatedEvent(Object source, String orderNo) {
            super(source);
            this.orderNo = orderNo;
        }

        public String getOrderNo() {
            return orderNo;
        }
    }

    /**
     * 方式一：实现 ApplicationListener 接口（在 registerListeners 阶段注册）
     */
    @Component
    @Order(1)
    static class InterfaceOrderListener implements ApplicationListener<OrderCreatedEvent> {
        @Override
        public void onApplicationEvent(OrderCreatedEvent event) {
            System.out.println("[监听器 1 - 接口方式] 收到订单事件: " + event.getOrderNo());
        }
    }

    /**
     * 方式二：使用 @EventListener 注解（在所有单例初始化完成后，由 EventListenerMethodProcessor 适配注册）
     */
    @Component
    static class AnnotationOrderListener {
        @EventListener
        @Order(2)
        public void handleOrderCreated(OrderCreatedEvent event) {
            System.out.println("[监听器 2 - @EventListener] 收到订单事件，触发短信通知: " + event.getOrderNo());
        }
    }
}

