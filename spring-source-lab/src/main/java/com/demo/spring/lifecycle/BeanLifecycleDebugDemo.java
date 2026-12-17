package com.demo.spring.lifecycle;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.beans.BeansException;
import org.springframework.beans.PropertyValues;
import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.BeanNameAware;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.InstantiationAwareBeanPostProcessor;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;
import org.springframework.stereotype.Component;

/**
 * 专题 1：单例 Bean 生命周期 ① ~ ⑩ 全链路走读
 * 推荐条件断点（条件均为 beanName.equals("lifecycleDemoBean")）：
 *   1. AbstractAutowireCapableBeanFactory#createBean      -> 观察 ① 实例化前短路
 *   2. AbstractAutowireCapableBeanFactory#doCreateBean    -> 观察 ②~⑧ 全主干
 *   3. DefaultSingletonBeanRegistry#addSingleton          -> 观察 ⑨ 写入一级缓存
 *   4. DisposableBeanAdapter#destroy                      -> 观察 ⑩ 三段式销毁
 */
public class BeanLifecycleDebugDemo {

    public static void main(String[] args) {
        System.out.println("====== 1. 启动容器 ======");
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(AppConfig.class);

        System.out.println("\n====== 2. ⑨ 入池就绪：获取并调用 Bean ======");
        LifecycleDemoBean bean = context.getBean(LifecycleDemoBean.class);
        System.out.println("实际对象类型: " + bean.getClass().getName());
        bean.doBusiness();

        System.out.println("\n====== 3. ⑩ 关闭容器：触发销毁 ======");
        context.close();
    }

    @Configuration
    @ComponentScan(basePackageClasses = BeanLifecycleDebugDemo.class)
    @EnableAspectJAutoProxy
    static class AppConfig {
        @Bean
        public static BeanFactoryPostProcessor initDestroyMethodConfigurer() {
            return beanFactory -> {
                BeanDefinition bd = beanFactory.getBeanDefinition("lifecycleDemoBean");
                bd.setInitMethodName("customInit");
                bd.setDestroyMethodName("customDestroy");
            };
        }
    }

    @Component
    static class HelperBean {
        public String help() {
            return "HelperBean 工作正常";
        }
    }

    @Component("lifecycleDemoBean")
    static class LifecycleDemoBean implements
            BeanNameAware,
            BeanClassLoaderAware,
            BeanFactoryAware,
            ApplicationContextAware,
            InitializingBean,
            DisposableBean {

        private HelperBean helperBean;
        private String osName;

        public LifecycleDemoBean() {
            System.out.println("[② 实例化] 调用无参构造器");
        }

        @Autowired
        public void setHelperBean(HelperBean helperBean) {
            this.helperBean = helperBean;
            System.out.println("[④ 属性填充] @Autowired 注入 HelperBean");
        }

        @Value("${os.name:UnknownOS}")
        public void setOsName(String osName) {
            this.osName = osName;
            System.out.println("[④ 属性填充] @Value 注入 os.name = " + osName);
        }

        @Override
        public void setBeanName(String name) {
            System.out.println("[⑤ Aware 回调] BeanNameAware -> " + name);
        }

        @Override
        public void setBeanClassLoader(ClassLoader classLoader) {
            System.out.println("[⑤ Aware 回调] BeanClassLoaderAware");
        }

        @Override
        public void setBeanFactory(BeanFactory beanFactory) throws BeansException {
            System.out.println("[⑤ Aware 回调] BeanFactoryAware");
        }

        @Override
        public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
            System.out.println("[⑥ 初始化前置 - Aware] ApplicationContextAware");
        }

        @PostConstruct
        public void postConstruct() {
            System.out.println("[⑥ 初始化前置 - 注解] @PostConstruct");
        }

        @Override
        public void afterPropertiesSet() {
            System.out.println("[⑦ 初始化方法 - 接口] InitializingBean.afterPropertiesSet()");
        }

        public void customInit() {
            System.out.println("[⑦ 初始化方法 - 自定义] customInit()");
        }

        public void doBusiness() {
            System.out.println("[业务执行] doBusiness() -> " + helperBean.help() + " / " + osName);
        }

        @PreDestroy
        public void preDestroy() {
            System.out.println("[⑩ 容器销毁 - 注解] @PreDestroy");
        }

        @Override
        public void destroy() {
            System.out.println("[⑩ 容器销毁 - 接口] DisposableBean.destroy()");
        }

        public void customDestroy() {
            System.out.println("[⑩ 容器销毁 - 自定义] customDestroy()");
        }
    }

    @Component
    static class CustomLifecyclePostProcessor implements InstantiationAwareBeanPostProcessor, PriorityOrdered {
        private boolean isTarget(String beanName) {
            return "lifecycleDemoBean".equals(beanName);
        }

        @Override
        public int getOrder() {
            return Ordered.HIGHEST_PRECEDENCE;
        }

        @Override
        public Object postProcessBeforeInstantiation(Class<?> beanClass, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[① 实例化前扩展] postProcessBeforeInstantiation() -> 返回 null");
            }
            return null;
        }

        @Override
        public boolean postProcessAfterInstantiation(Object bean, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[③ 实例化后扩展] postProcessAfterInstantiation() -> 返回 true");
            }
            return true;
        }

        @Override
        public PropertyValues postProcessProperties(PropertyValues pvs, Object bean, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[④ 属性填充扩展] postProcessProperties()");
            }
            return pvs;
        }

        @Override
        public Object postProcessBeforeInitialization(Object bean, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[⑥ 初始化前置] 自定义 postProcessBeforeInitialization()");
            }
            return bean;
        }

        @Override
        public Object postProcessAfterInitialization(Object bean, String beanName) {
            if (isTarget(beanName)) {
                System.out.println("[⑧ 初始化后置] 自定义 postProcessAfterInitialization()");
            }
            return bean;
        }
    }

    @Aspect
    @Component
    static class DemoAspect {
        @Before("execution(* *..LifecycleDemoBean.doBusiness(..))")
        public void beforeBusiness() {
            System.out.println("[★ AOP 切面通知] @Before 拦截 doBusiness()");
        }
    }
}
