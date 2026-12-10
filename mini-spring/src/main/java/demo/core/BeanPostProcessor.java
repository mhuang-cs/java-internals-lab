package demo.core;


// ========== 3. BeanPostProcessor：加工扩展点（AOP 底层底座） ==========

/**
 * Bean 后置处理器扩展接口。
 * <p>
 * 提供在 Bean 生命周期初始化完成后对其进行自定义加工或替换的扩展点，
 * 是 Spring 实现 AOP 动态代理（将原始 Bean 包装为代理对象）的核心底层机制。
 */
public interface BeanPostProcessor {

    /**
     * 在 Bean 完成属性注入及 {@code @PostConstruct} 初始化回调之后调用。
     *
     * @param bean     已完成初始化的 Bean 实例（或前一个处理器返回的对象）
     * @param beanName 当前 Bean 在容器中的唯一名称
     * @return 最终放入容器的 Bean 实例（可返回原对象，也可返回增强后的代理对象）
     */
    Object postProcessAfterInitialization(Object bean, String beanName);
}
