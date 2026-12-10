package demo;

import demo.aop.LoggingBeanPostProcessor;
import demo.core.MiniApplicationContext;
import demo.service.UserService;

import java.io.File;
import java.lang.annotation.*;
import java.lang.reflect.*;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mini-Spring 演示程序启动入口。
 * <p>
 * 串联展示容器初始化、AOP 后置处理器注册、组件扫描、单例预实例化以及通过代理对象调用业务方法的完整流程。
 */
public class MiniSpringDemo {

    /**
     * 演示入口方法。
     *
     * @param args 命令行参数（未使用）
     * @throws Exception 包扫描或反射初始化异常
     */
    public static void main(String[] args) throws Exception {
        // 1. 创建 Mini-Spring 核心容器
        MiniApplicationContext ctx = new MiniApplicationContext();
        // 2. 注册 AOP 日志后置处理器（必须在 Bean 实例化前注册，确保所有 Bean 都能经过其加工）
        ctx.addBeanPostProcessor(new LoggingBeanPostProcessor());
        // 3. 扫描 demo 包及其子包，将带 @Component 的类注册为 BeanDefinition
        ctx.scan("demo");
        // 4. 触发所有单例 Bean 的预实例化、依赖注入、@PostConstruct 初始化及动态代理织入
        ctx.preInstantiateSingletons();
        // 5. 获取 Bean 并调用业务方法（此处返回的是 JDK 动态代理对象，因此需用 UserService 接口接收）
        UserService us = (UserService) ctx.getBean("userServiceImpl");
        us.sayHi();
    }
}
