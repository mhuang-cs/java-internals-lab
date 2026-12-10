package demo.aop;



import demo.core.BeanPostProcessor;

import java.lang.reflect.Proxy;

/**
 * 基于 JDK 动态代理的耗时日志后置处理器（极简版 Spring AOP 演示）。
 * <p>
 * 在 Bean 初始化完成后，对符合切点条件的业务 Bean 生成动态代理对象，
 * 在不侵入业务代码的前提下自动统计并打印方法执行耗时。
 */
public class LoggingBeanPostProcessor implements BeanPostProcessor {

    /**
     * 拦截实现了 {@code UserService} 相关接口的 Bean，将其包装为 JDK 动态代理对象。
     *
     * @param bean     已完成初始化的原始 Bean 实例
     * @param beanName Bean 名称
     * @return 若命中拦截规则则返回动态代理对象，否则原样返回 {@code bean}
     */
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        Class<?>[] interfaces = bean.getClass().getInterfaces();
        // 切点过滤：JDK 动态代理要求目标类必须实现接口，且此处仅代理首接口名包含 "UserService" 的 Bean
        if (interfaces.length == 0 || !interfaces[0].getSimpleName().contains("UserService")) {
            return bean;
        }
        // 生成 JDK 动态代理，在目标方法执行前后织入耗时统计逻辑（环绕通知效果）
        return Proxy.newProxyInstance(bean.getClass().getClassLoader(), interfaces,
                (proxy, method, args) -> {
                    long start = System.currentTimeMillis();
                    Object result = method.invoke(bean, args); // 委托给原始目标对象执行实际业务逻辑
                    System.out.println("[代理] " + method.getName() + "() 耗时 " + (System.currentTimeMillis() - start) + "ms");
                    return result;
                });
    }
}
