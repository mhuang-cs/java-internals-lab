# mini-spring：极简 Spring IoC 容器与动态代理 AOP 内核

本模块使用 **纯 JDK 标准库（零第三方依赖）** 完整复现了 Spring 容器从扫描、注册元数据、实例化、依赖注入到动态代理织入的核心生命周期主线。

---

## 🔄 Bean 生命周期执行流程

```text
  [1. scan("demo")] ──▶ 递归扫描 .class 文件，筛选 @Component 组件
          │
          ▼
  [2. register()]   ──▶ 生成 BeanDefinition（记录 Class 与 @Autowired 字段，不实例化）
          │
          ▼
  [3. preInstantiateSingletons()] ──▶ 遍历注册表触发 getBean(name)
          │
          ▼
  ┌─────────────────────────────────────────────────────────────────────┐
  │ doCreateBean() 单个 Bean 创建流水线                                 │
  │                                                                     │
  │  ① 反射实例化：getDeclaredConstructor().setAccessible(true)         │
  │         │                                                           │
  │         ▼                                                           │
  │  ② 属性填充 (populateBean)：按类型 isAssignableFrom 递归注入依赖    │
  │         │                                                           │
  │         ▼                                                           │
  │  ③ 初始化回调 (invokeInitMethod)：执行 @PostConstruct 方法          │
  │         │                                                           │
  │         ▼                                                           │
  │  ④ 后置增强 (BeanPostProcessor)：JDK Proxy 生成代理替换原对象引用   │
  │         │                                                           │
  │         ▼                                                           │
  │  ⑤ 写入一级缓存：singletonPool.put(name, bean)                      │
  └─────────────────────────────────────────────────────────────────────┘
```

---

## 📌 核心设计要点

1. **元数据与实例分离（`BeanDefinition`）：** 扫描阶段仅解析注解信息存入 `registry` 登记册，实现懒加载与统一预实例化控制。
2. **突破包私有访问限制：** `UserServiceImpl` 刻意声明为 `package-private`（非 `public`），验证容器通过 `setAccessible(true)` 完成反射构造与私有字段注入的能力。
3. **无侵入 AOP 织入（`BeanPostProcessor`）：** `LoggingBeanPostProcessor` 在 `@PostConstruct` 之后介入，对实现了 `UserService` 接口的 Bean 返回 `Proxy.newProxyInstance` 动态代理对象，透明统计方法执行耗时。
4. **边界说明：** 当前原型聚焦核心主干流程，未引入三级缓存机制，因此暂不支持循环依赖。

---

## ▶️ 运行方式

在 IntelliJ IDEA 中打开根目录 `pom.xml` 后，直接运行 `demo.MiniSpringDemo#main` 即可。
