# java-internals-lab

> **Java 核心框架内核与现代并发原型实验室（JDK 21）**  
> 脱离第三方框架黑盒，以最小可运行代码（Minimal Runnable Prototypes）拆解 Spring IoC/AOP、JUC 并发与虚拟线程、自定义 RPC 等底层核心实现原理。

---

## 🧭 实验室模块总览（Roadmap）

| 模块名称 | 状态 | 核心机制与实现要点 | 技术关键字 |
| :--- | :---: | :--- | :--- |
| **[`mini-spring`](./mini-spring)** | ✅ 已完成 | 包扫描注册 `BeanDefinition`、`@Autowired` 按类型递归依赖注入、`@PostConstruct` 生命周期回调、基于 JDK 动态代理的 `BeanPostProcessor` 切面织入 | `Reflection` · `IoC/DI` · `Dynamic Proxy` |
| `mini-concurrency` | 🚧 规划中 | 手写有界阻塞队列与线程池淘汰策略；JDK 21 虚拟线程（Virtual Threads）吞吐对比及 `synchronized` Pinning 现象复现 | `JUC` · `Virtual Threads` · `StructuredTaskScope` |
| `mini-aqs-lock` | 🚧 规划中 | 基于 `VarHandle` + CAS + `LockSupport` + CLH 双向队列手写可重入独占锁（公平/非公平模式） | `CAS` · `LockSupport` · `AQS` |
| `mini-rpc` | 🚧 规划中 | Netty 自定义二进制协议编解码（解决粘包/拆包）、动态代理远程调用与本地注册中心路由 | `Netty` · `Custom Protocol` · `SPI` |

---

## 🏗️ 工程结构

```text
java-internals-lab/
├── pom.xml                  # Maven 父工程：统一锁定 JDK 21 与依赖版本仲裁（不强制引入第三方包）
├── README.md                # 实验室总览与架构说明
└── mini-spring/             # 子模块 1：纯 JDK 零依赖手写 Spring IoC/AOP 内核
    ├── pom.xml
    ├── README.md
    └── src/main/java/demo/
        ├── MiniSpringDemo.java               # 容器启动与代理调用演示入口
        ├── annotation/                       # @Component / @Autowired / @PostConstruct
        ├── aop/                              # LoggingBeanPostProcessor（JDK 动态代理耗时切面）
        ├── core/                             # MiniApplicationContext / BeanDefinition / BeanPostProcessor
        ├── dao/                              # UserDao（数据访问层示例 Bean）
        └── service/                          # UserService / UserServiceImpl（包私有实现类反射注入验证）
```

---

## 🚀 快速开始

### 环境要求
* **JDK 21+**
* **Maven 3.8+**

### 编译与运行示例

```bash
# 1. 在根目录编译全部模块
mvn clean compile

# 2. 运行 mini-spring 核心容器演示
java -cp mini-spring/target/classes demo.MiniSpringDemo
```

**预期输出：**

```text
[UserDao.init] 连接池初始化完成
[UserServiceImpl.init] 依赖已注入
[UserServiceImpl] 查到的用户 = user-001
[代理] sayHi() 耗时 0ms
```

---

## 📄 License

本项目采用 [MIT License](./LICENSE) 开源许可。
