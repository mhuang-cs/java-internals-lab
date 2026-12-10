package demo.service;

// ========== 5. 业务 Bean 与模拟 AOP 后置处理器 ==========

/**
 * 用户业务服务接口。
 * <p>
 * 定义对外暴露的业务契约；同时也是 {@link demo.aop.LoggingBeanPostProcessor}
 * 使用 JDK 动态代理（基于接口代理）生成代理对象所依赖的接口类型。
 */
public interface UserService {
    /** 执行示例业务操作（查询并输出用户信息） */
    void sayHi();
}
