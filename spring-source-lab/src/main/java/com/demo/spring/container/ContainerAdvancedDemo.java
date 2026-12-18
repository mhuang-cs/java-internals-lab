package com.demo.spring.container;

import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 专题 7：Spring 容器高频底层机制三合一
 *   Part 1: @Configuration Full 模式（proxyBeanMethods=true）vs Lite 模式（proxyBeanMethods=false）
 *   Part 2: FactoryBean vs BeanFactory（getBean("carFactory") vs getBean("&carFactory")）
 *   Part 3: 单例 Bean 注入 Prototype Bean 失效现象与 ObjectProvider 解决方案
 *
 * 推荐断点：
 *   1. ConfigurationClassPostProcessor#enhanceConfigurationClasses -> Full 模式生成配置类 CGLIB 代理
 *   2. ConfigurationClassEnhancer.BeanMethodInterceptor#intercept  -> 拦截 @Bean 内部互调，直接从容器取单例
 *   3. AbstractBeanFactory#getObjectForBeanInstance                -> 判断 & 前缀，决定返回 FactoryBean 还是 getObject()
 */
public class ContainerAdvancedDemo {

    public static void main(String[] args) {
        demoFullVsLiteConfig();
        demoFactoryBean();
        demoSingletonInjectPrototype();
    }

    // ==================== Part 1：@Configuration Full vs Lite ====================

    private static void demoFullVsLiteConfig() {
        System.out.println("====== Part 1：@Configuration Full 模式 vs Lite 模式 ======");

        try (AnnotationConfigApplicationContext fullCtx = new AnnotationConfigApplicationContext(FullConfig.class)) {
            FullConfig config = fullCtx.getBean(FullConfig.class);
            Engine engine = fullCtx.getBean(Engine.class);
            Car car = fullCtx.getBean(Car.class);
            System.out.println("[Full 模式] 配置类实际类型: " + config.getClass().getName());
            System.out.println("[Full 模式] Car 中 engine 与容器中 Engine 是否同一单例: " + (car.getEngine() == engine));
        }

        try (AnnotationConfigApplicationContext liteCtx = new AnnotationConfigApplicationContext(LiteConfig.class)) {
            LiteConfig config = liteCtx.getBean(LiteConfig.class);
            Engine engine = liteCtx.getBean(Engine.class);
            Car car = liteCtx.getBean(Car.class);
            System.out.println("[Lite 模式] 配置类实际类型: " + config.getClass().getName());
            System.out.println("[Lite 模式] Car 中 engine 与容器中 Engine 是否同一单例: " + (car.getEngine() == engine));
        }
    }

    @Configuration(proxyBeanMethods = true) // 默认值，Full 模式：会生成 CGLIB 代理拦截 @Bean 方法互调
    static class FullConfig {
        @Bean
        public Engine engine() {
            return new Engine("V8-Full");
        }

        @Bean
        public Car car() {
            // 被 CGLIB 拦截：不会重复 new，直接从 BeanFactory 取单实例
            return new Car(engine());
        }
    }

    @Configuration(proxyBeanMethods = false) // Lite 模式（同 @Component 中写 @Bean）：不生成代理
    static class LiteConfig {
        @Bean
        public Engine engine() {
            return new Engine("V8-Lite");
        }

        @Bean
        public Car car() {
            // 普通 Java 方法调用：直接 new 出一个不受容器管理的新 Engine
            return new Car(engine());
        }
    }

    static class Engine {
        private final String model;

        public Engine(String model) {
            this.model = model;
        }

        @Override
        public String toString() {
            return model + "@" + Integer.toHexString(System.identityHashCode(this));
        }
    }

    static class Car {
        private final Engine engine;

        public Car(Engine engine) {
            this.engine = engine;
        }

        public Engine getEngine() {
            return engine;
        }

        @Override
        public String toString() {
            return "Car{engine=" + engine + "}";
        }
    }

    // ==================== Part 2：FactoryBean vs BeanFactory ====================

    private static void demoFactoryBean() {
        System.out.println("\n====== Part 2：FactoryBean 获取产物 vs 获取工厂本身（& 前缀）======");
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(CarFactoryBean.class)) {
            Object product = ctx.getBean("carFactory");
            Object factory = ctx.getBean("&carFactory");

            System.out.println("getBean(\"carFactory\")  返回类型: " + product.getClass().getSimpleName() + " -> " + product);
            System.out.println("getBean(\"&carFactory\") 返回类型: " + factory.getClass().getSimpleName());
        }
    }

    @Component("carFactory")
    static class CarFactoryBean implements FactoryBean<Car> {
        @Override
        public Car getObject() {
            // MyBatis 的 SqlSessionFactoryBean / MapperFactoryBean 就是利用这个机制定制复杂对象创建
            return new Car(new Engine("FactoryBean-Electric"));
        }

        @Override
        public Class<?> getObjectType() {
            return Car.class;
        }

        @Override
        public boolean isSingleton() {
            return true;
        }
    }

    // ==================== Part 3：单例注入原型 Bean ====================

    private static void demoSingletonInjectPrototype() {
        System.out.println("\n====== Part 3：单例 Bean 注入 Prototype Bean 失效与解决 ======");
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(
                SingletonHolder.class, PrototypeTask.class)) {
            SingletonHolder holder = ctx.getBean(SingletonHolder.class);

            PrototypeTask fixed1 = holder.getFixedTask();
            PrototypeTask fixed2 = holder.getFixedTask();
            System.out.println("[直接 @Autowired 注入] 两次获取是否同一对象（失效）: " + (fixed1 == fixed2)
                    + " -> " + fixed1 + " / " + fixed2);

            PrototypeTask fresh1 = holder.getFreshTask();
            PrototypeTask fresh2 = holder.getFreshTask();
            System.out.println("[使用 ObjectProvider] 两次获取是否同一对象（生效）: " + (fresh1 == fresh2)
                    + " -> " + fresh1 + " / " + fresh2);
        }
    }

    @Component
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    static class PrototypeTask {
        private static final AtomicInteger SEQ = new AtomicInteger(1);
        private final int id = SEQ.getAndIncrement();

        @Override
        public String toString() {
            return "PrototypeTask#" + id;
        }
    }

    @Component
    static class SingletonHolder {
        // 只在 SingletonHolder 初始化时注入一次，后续永远是同一个实例
        @Autowired
        private PrototypeTask fixedTask;

        // 推荐解法：通过 ObjectProvider（或 @Lookup）每次从容器按需获取新原型实例
        @Autowired
        private ObjectProvider<PrototypeTask> taskProvider;

        public PrototypeTask getFixedTask() {
            return fixedTask;
        }

        public PrototypeTask getFreshTask() {
            return taskProvider.getObject();
        }
    }
}

