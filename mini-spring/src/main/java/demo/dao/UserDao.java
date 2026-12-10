package demo.dao;

import demo.annotation.Component;
import demo.annotation.PostConstruct;

/**
 * 用户数据访问层（DAO）示例 Bean。
 * <p>
 * 标注 {@code @Component} 由容器自动扫描注册（默认 Bean 名称为 {@code userDao}），
 * 被 {@link demo.service.UserService} 通过 {@code @Autowired} 依赖注入。
 */
@Component
public class UserDao {

    /**
     * 初始化生命周期回调方法，在容器实例化该 Bean 后自动执行，模拟连接池等资源初始化。
     */
    @PostConstruct
    void init() { System.out.println("[UserDao.init] 连接池初始化完成"); }

    /**
     * 模拟从数据源查询用户标识。
     *
     * @return 模拟的用户 ID 字符串
     */
    public String query() { return "user-001"; }
}
