package demo.core;

import demo.annotation.Autowired;
import demo.annotation.Component;
import demo.annotation.PostConstruct;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

// ========== 4. 核心容器实现 ==========

/**
 * 极简版 Spring IoC 容器实现。
 * <p>
 * 完整演示了容器启动与 Bean 生命周期的核心流程：
 * <ol>
 *   <li>包扫描：递归扫描指定包路径下的 {@code .class} 文件，识别 {@code @Component} 组件。</li>
 *   <li>元数据注册：构建 {@link BeanDefinition} 存入注册表（只登记，不实例化）。</li>
 *   <li>实例化与装配：反射实例化 -> 按类型递归注入 {@code @Autowired} 字段 -> 执行 {@code @PostConstruct} 回调。</li>
 *   <li>后置增强与缓存：依次执行 {@link BeanPostProcessor}（如织入 AOP 动态代理），并将成品存入单例池。</li>
 * </ol>
 * 注意：当前精简实现未引入三级缓存，因此不支持循环依赖。
 */
public class MiniApplicationContext {
    /** Bean 定义注册表（BeanName -> BeanDefinition），使用 LinkedHashMap 保持扫描注册顺序 */
    private final Map<String, BeanDefinition> registry = new LinkedHashMap<>();  // 登记册
    /** 一级缓存 / 单例池（BeanName -> 成品 Bean 或代理对象），使用 ConcurrentHashMap 保证并发访问安全 */
    private final Map<String, Object> singletonPool = new ConcurrentHashMap<>(); // 单例池
    /** 已注册的 Bean 后置处理器链，将在每个 Bean 初始化后按注册顺序依次执行 */
    private final List<BeanPostProcessor> postProcessors = new ArrayList<>();

    /**
     * 向容器注册一个 {@link BeanPostProcessor} 扩展点。
     * 应在调用 {@link #preInstantiateSingletons()} 之前完成注册，才能对后续创建的 Bean 生效。
     *
     * @param p 后置处理器实例
     */
    public void addBeanPostProcessor(BeanPostProcessor p) { postProcessors.add(p); }

    // 阶段一：包扫描

    /**
     * 扫描指定基础包及其所有子包，发现并注册标注了 {@code @Component} 的组件类。
     *
     * @param basePackage 要扫描的根包名（例如 {@code "demo"}）
     * @throws Exception 类路径解析或类加载失败时抛出
     */
    public void scan(String basePackage) throws Exception {
        // 将包名中的 "." 替换为目录分隔符 "/"，以便通过 ClassLoader 定位物理目录
        String path = basePackage.replace('.', '/');
        URL url = this.getClass().getClassLoader().getResource(path);
        if (url == null) throw new RuntimeException("要扫描的包不存在: " + path);
        scanDir(basePackage, new File(url.toURI()));
    }

    /**
     * 递归遍历文件系统目录，加载顶层 {@code .class} 文件并筛选带有 {@code @Component} 注解的类。
     *
     * @param basePackage 当前目录对应的完整包名
     * @param dir         当前遍历的目录文件对象
     * @throws Exception 类加载失败时抛出
     */
    private void scanDir(String basePackage, File dir) throws Exception {
        for (File f : Objects.requireNonNull(dir.listFiles())) {
            if (f.isDirectory()) {
                // 子目录递归扫描，同步拼接子包名
                scanDir(basePackage + "." + f.getName(), f);
            } else if (f.getName().endsWith(".class") && !f.getName().contains("$")) {
                // 仅处理顶层类字节码，跳过包含 "$" 的匿名类或内部类
                String className = basePackage + "." + f.getName().replace(".class", "");
                Class<?> clazz = Class.forName(className);
                if (clazz.isAnnotationPresent(Component.class)) {
                    register(clazz); // 命中 @Component，进入阶段二
                }
            }
        }
    }

    // 阶段二：注册 BeanDefinition（只登记，不实例化）

    /**
     * 解析目标类的注解信息并生成 {@link BeanDefinition} 注册到 {@link #registry}。
     * 默认采用类名首字母小写作为 Bean 名称（如 {@code UserDao -> userDao}）。
     *
     * @param clazz 标注了 {@code @Component} 的组件类
     */
    private void register(Class<?> clazz) {
        String name = lowerFirst(clazz.getSimpleName());
        BeanDefinition bd = new BeanDefinition(clazz);
        // 预先提取所有带 @Autowired 的字段名，供后续属性填充阶段使用
        for (Field f : clazz.getDeclaredFields()) {
            if (f.isAnnotationPresent(Autowired.class)) {
                bd.autowiredFields.add(f.getName());
            }
        }
        registry.put(name, bd);
    }

    // 阶段三：预实例化所有单例 Bean

    /**
     * 遍历注册表，提前创建并初始化所有已注册的 Bean（对应 Spring 容器刷新时的预实例化阶段）。
     */
    public void preInstantiateSingletons() {
        for (String name : registry.keySet()) {
            getBean(name);
        }
    }

    /**
     * 按名称从容器中获取 Bean 实例。
     * 优先从单例池直接返回已创建的成品；若尚未创建，则根据注册表中的定义触发创建流程。
     *
     * @param name Bean 名称
     * @return 容器托管的 Bean 实例（若被后置处理器增强，则返回代理对象）
     */
    public Object getBean(String name) {
        Object existing = singletonPool.get(name);
        if (existing != null) return existing; // 命中单例池直接返回
        BeanDefinition bd = registry.get(name);
        if (bd == null) throw new RuntimeException("找不到 Bean: " + name);
        return doCreateBean(name, bd);
    }

    /**
     * 执行单个 Bean 的完整创建生命周期：
     * 实例化 -> 属性注入 -> {@code @PostConstruct} 初始化 -> {@link BeanPostProcessor} 加工 -> 写入单例池。
     *
     * @param name Bean 名称
     * @param bd   Bean 的元数据定义
     * @return 创建并加工完成的 Bean 实例
     */
    private Object doCreateBean(String name, BeanDefinition bd) {
        try {
            // ① 反射实例化空对象（调用无参构造器，包私有类/非 public 构造器需开启访问权限）
            java.lang.reflect.Constructor<?> ctor = bd.clazz.getDeclaredConstructor();
            ctor.setAccessible(true);
            Object bean = ctor.newInstance();
            // ② 属性填充（按类型查找并递归触发依赖 Bean 创建）
            populateBean(name, bd, bean);
            // ③ 执行 @PostConstruct 初始化方法（此时所有依赖已就绪）
            invokeInitMethod(bd, bean);
            // ④ 执行 BeanPostProcessor 加工链（如织入动态代理，可能替换原始 bean 引用）
            for (BeanPostProcessor p : postProcessors) {
                bean = p.postProcessAfterInitialization(bean, name);
            }
            // ⑤ 将最终成品（原始对象或代理对象）放入单例池缓存
            if (bd.singleton) singletonPool.put(name, bean);
            return bean;
        } catch (Exception e) {
            throw new RuntimeException("创建 Bean 失败: " + name, e);
        }
    }

    /**
     * 为目标 Bean 填充所有标注了 {@code @Autowired} 的依赖字段。
     *
     * @param beanName 当前 Bean 名称（用于异常定位）
     * @param bd       当前 Bean 的元数据定义
     * @param bean     尚未完成装配的 Bean 实例
     * @throws Exception 反射访问或赋值失败时抛出
     */
    private void populateBean(String beanName, BeanDefinition bd, Object bean) throws Exception {
        for (String fieldName : bd.autowiredFields) {
            Field field = bd.clazz.getDeclaredField(fieldName);
            field.setAccessible(true); // 突破 private 字段访问限制
            Object dep = getBeanByType(field.getType(), beanName, fieldName);
            field.set(bean, dep);
        }
    }

    /**
     * 按类型（byType）从注册表中查找并获取匹配的依赖 Bean。
     * 使用 {@link Class#isAssignableFrom(Class)} 支持按接口或父类类型匹配具体实现类。
     *
     * @param type      所需依赖的目标类型
     * @param caller    请求依赖的 Bean 名称（用于报错信息）
     * @param fieldName 请求依赖的字段名称（用于报错信息）
     * @return 匹配的依赖 Bean 实例
     */
    private Object getBeanByType(Class<?> type, String caller, String fieldName) {
        for (Map.Entry<String, BeanDefinition> e : registry.entrySet()) {
            if (type.isAssignableFrom(e.getValue().clazz)) {
                return getBean(e.getKey()); // 命中后通过 getBean 递归创建或复用依赖
            }
        }
        throw new RuntimeException(caller + "." + fieldName + " 找不到类型 " + type + " 的 Bean");
    }

    /**
     * 反射查找并执行目标类中所有标注了 {@code @PostConstruct} 的无参初始化方法。
     *
     * @param bd   当前 Bean 的元数据定义
     * @param bean 已完成依赖注入的 Bean 实例
     * @throws Exception 反射调用失败时抛出
     */
    private void invokeInitMethod(BeanDefinition bd, Object bean) throws Exception {
        for (Method m : bd.clazz.getDeclaredMethods()) {
            if (m.isAnnotationPresent(PostConstruct.class)) {
                m.setAccessible(true); // 支持非 public 的初始化方法
                m.invoke(bean);
            }
        }
    }

    /**
     * 将字符串首字母转为小写，用于按类名生成默认 Bean 名称。
     *
     * @param s 类简名
     * @return 首字母小写后的 Bean 名称
     */
    private String lowerFirst(String s) {
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
