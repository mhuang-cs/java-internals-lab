package demo.core;

import java.util.ArrayList;
import java.util.List;

// ========== 2. BeanDefinition：创建说明书（元数据，非对象实例） ==========

/**
 * Bean 的元数据定义类（“创建说明书”）。
 * <p>
 * 用于在包扫描阶段保存 Bean 的类型信息、作用域标记及待注入字段清单，
 * 本身不持有 Bean 对象实例，供容器在实例化阶段按图索骥地创建与装配 Bean。
 */
public class BeanDefinition {
    /** 目标 Bean 对应的 Class 对象，用于反射创建实例与查找字段/方法 */
    Class<?> clazz;

    /** 是否为单例模式（默认 true；为 true 时创建完成后会缓存在单例池中复用） */
    boolean singleton = true;

    /** 预先解析并记录标注了 @Autowired 的字段名称列表，避免创建 Bean 时重复扫描注解 */
    List<String> autowiredFields = new ArrayList<>();

    /**
     * 基于目标类的 Class 对象构造 BeanDefinition。
     *
     * @param clazz 被容器托管的目标类
     */
    BeanDefinition(Class<?> clazz) { this.clazz = clazz; }
}
