package com.demo.spring.init;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.InstantiationAwareBeanPostProcessor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;

/**
 * 对比实验 2：Spring Bean 生命周期如何包裹普通 Java 初始化 + Spring 构造器选择优先级
 *
 * 重点观察：
 * 1. 普通 Java 的「静态块 -> 实例块 -> 构造器」完整发生在 Spring 的【② 实例化】阶段内部。
 * 2. Spring 构造器选择规则（面试高频）：
 *    - 规则 A：只有 1 个有参构造器（无无参构造） -> Spring 自动使用该有参构造并注入依赖（无需 @Autowired）。
 *    - 规则 B：同时存在无参构造和有参构造，且都没加 @Autowired -> Spring 默认优先走【无参构造】。
 *    - 规则 C：同时存在无参构造和有参构造，有参构造标了 @Autowired -> Spring 强制走标了 @Autowired 的【有参构造】。
 */
public class SpringVsJavaLifecycleDemo {

    public static void main(String[] args) {
        System.out.println("====== Part 1：观察 JVM 初始化嵌套在 Spring Bean 生命周期中的完整顺序 ======");
        // 直接注册类，不开启包扫描，避免干扰其他 Demo
        AnnotationConfigApplicationContext ctx1 = new AnnotationConfigApplicationContext(
                LifecycleTracerPostProcessor.class,
                HelperDep.class,
                ChildSpringBean.class
        );

        System.out.println("\n------ 容器启动完成，手动调用 Bean 的接口方法与继承方法 ------");
        GreetingService bean = ctx1.getBean(GreetingService.class);
        bean.greet();
        ((ChildSpringBean) bean).baseMethod();

        System.out.println("\n------ 关闭容器，触发 Spring 销毁流程 ------");
        ctx1.close();

        System.out.println("\n====== Part 2：验证 Spring 面对有参/无参构造时的选择优先级 ======");
        AnnotationConfigApplicationContext ctx2 = new AnnotationConfigApplicationContext(
                HelperDep.class,
                SingleParamConstructorBean.class,
                MultiConstructorDefaultBean.class,
                MultiConstructorAutowiredBean.class
        );
        ctx2.close();
    }

    // ==================== Part 1 相关类 ====================

    interface GreetingService {
        void greet();
    }

    @Component("helperDep")
    static class HelperDep {
        public String info() {
            return "HelperDep 已就绪";
        }
    }

    static class BaseBean {
        static {
            System.out.println("  [JVM 父类 - 静态代码块] BaseBean static{}");
        }

        {
            System.out.println("  [JVM 父类 - 实例代码块] BaseBean {}");
        }

        public BaseBean() {
            System.out.println("  [JVM 父类 - 无参构造] BaseBean()");
        }

        public void baseMethod() {
            System.out.println("[手动调用 - 继承的父类方法] BaseBean.baseMethod()");
        }
    }

    @Component("childSpringBean")
    static class ChildSpringBean extends BaseBean
            implements GreetingService, InitializingBean, DisposableBean {

        static {
            System.out.println("  [JVM 子类 - 静态代码块] ChildSpringBean static{}");
        }

        {
            System.out.println("  [JVM 子类 - 实例代码块] ChildSpringBean {}");
        }

        private HelperDep constructorDep;
        private HelperDep setterDep;

        public ChildSpringBean() {
            System.out.println("  [JVM 子类 - 无参构造] ChildSpringBean() -> 不会执行，因为有参构造标了 @Autowired");
        }

        @Autowired
        public ChildSpringBean(HelperDep constructorDep) {
            this.constructorDep = constructorDep;
            System.out.println("  [JVM 子类 - 有参构造] ChildSpringBean(HelperDep) -> Spring 构造器注入完成");
        }

        @Autowired
        public void setSetterDep(HelperDep setterDep) {
            this.setterDep = setterDep;
            System.out.println("[Spring ④ 属性填充] @Autowired Setter 注入完成");
        }

        @PostConstruct
        public void postConstruct() {
            System.out.println("[Spring ⑥ 初始化前置] @PostConstruct");
        }

        @Override
        public void afterPropertiesSet() {
            System.out.println("[Spring ⑦ 初始化方法] InitializingBean.afterPropertiesSet()");
        }

        @Override
        public void greet() {
            System.out.println("[手动调用 - 接口实现方法] greet() -> 构造注入: "
                    + constructorDep.info() + " | Setter注入: " + setterDep.info());
        }

        @PreDestroy
        public void preDestroy() {
            System.out.println("[Spring ⑩ 销毁] @PreDestroy");
        }

        @Override
        public void destroy() {
            System.out.println("[Spring ⑩ 销毁] DisposableBean.destroy()");
        }
    }

    static class LifecycleTracerPostProcessor implements InstantiationAwareBeanPostProcessor {
        private boolean isTarget(String beanName) {
            return "childSpringBean".equals(beanName);
        }

        @Override
        public Object postProcessBeforeInstantiation(Class<?> beanClass, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[Spring ① 实例化前] postProcessBeforeInstantiation() -> 即将进入 JVM 类初始化与构造器");
            }
            return null;
        }

        @Override
        public boolean postProcessAfterInstantiation(Object bean, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[Spring ③ 实例化后] postProcessAfterInstantiation() -> JVM 对象创建完毕，交还 Spring");
            }
            return true;
        }

        @Override
        public Object postProcessAfterInitialization(Object bean, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[Spring ⑧ 初始化后] postProcessAfterInitialization() -> Bean 就绪入一级缓存");
            }
            return bean;
        }
    }

    // ==================== Part 2：Spring 构造器选择策略对比 ====================

    /** 场景 1：只有一个有参构造，没写 @Autowired -> Spring 4.3+ 自动推断并注入 */
    @Component
    static class SingleParamConstructorBean {
        public SingleParamConstructorBean(HelperDep dep) {
            System.out.println("[构造器规则 A] SingleParamConstructorBean -> 唯一有参构造自动生效 (" + dep.info() + ")");
        }
    }

    /** 场景 2：同时有无参和有参构造，均无 @Autowired -> 默认走无参构造 */
    @Component
    static class MultiConstructorDefaultBean {
        public MultiConstructorDefaultBean() {
            System.out.println("[构造器规则 B] MultiConstructorDefaultBean -> 同时存在无参/有参且无 @Autowired，默认走【无参构造】");
        }

        public MultiConstructorDefaultBean(HelperDep dep) {
            System.out.println("[构造器规则 B] 有参构造（不会被调用）");
        }
    }

    /** 场景 3：同时有无参和有参构造，有参标了 @Autowired -> 走标注解的有参构造 */
    @Component
    static class MultiConstructorAutowiredBean {
        public MultiConstructorAutowiredBean() {
            System.out.println("[构造器规则 C] 无参构造（不会被调用）");
        }

        @Autowired
        public MultiConstructorAutowiredBean(HelperDep dep) {
            System.out.println("[构造器规则 C] MultiConstructorAutowiredBean -> 有参构造标了 @Autowired，优先走【有参构造】(" + dep.info() + ")");
        }
    }
}

