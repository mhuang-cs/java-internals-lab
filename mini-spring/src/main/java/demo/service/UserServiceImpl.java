package demo.service;


import demo.annotation.Autowired;
import demo.annotation.Component;
import demo.annotation.PostConstruct;
import demo.dao.UserDao;

/**
 * {@link UserService} 的默认业务实现类。
 * <p>
 * 故意声明为包私有（package-private）类，用于验证容器通过反射 {@code setAccessible(true)}
 * 实例化非 public 组件并完成依赖注入的能力。默认注册名称为 {@code userServiceImpl}。
 */
@Component
class UserServiceImpl implements UserService {
    /** 由容器按类型自动注入的数据访问层依赖 */
    @Autowired
    private UserDao userDao;

    /**
     * 生命周期初始化回调，在 {@link #userDao} 完成注入之后由容器自动调用。
     */
    @PostConstruct
    void init() { System.out.println("[UserServiceImpl.init] 依赖已注入"); }

    /**
     * 核心业务方法实现；通过容器获取并调用时，会被 {@link demo.aop.LoggingBeanPostProcessor} 代理以记录耗时。
     */
    @Override public void sayHi() { System.out.println("[UserServiceImpl] 查到的用户 = " + userDao.query()); }
}
