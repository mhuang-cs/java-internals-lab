package com.demo.spring.txpitfall;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import javax.sql.DataSource;
import java.util.List;

/**
 * 专题 6：声明式事务 @Transactional 四大经典失效场景与修复验证
 * 推荐断点：
 *   1. AbstractFallbackTransactionAttributeSource#computeTransactionAttribute -> 观察非 public 方法返回 null
 *   2. TransactionAspectSupport#completeTransactionAfterThrowing              -> 观察 rollbackOn 对受检异常返回 false
 *   3. TransactionInterceptor#invoke                                          -> 观察 this 自调用根本不会进入该断点
 */
public class TransactionPitfallsDemo {

    public static void main(String[] args) {
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(AppConfig.class);

        JdbcTemplate jdbcTemplate = context.getBean(JdbcTemplate.class);
        jdbcTemplate.execute("CREATE TABLE t_pitfall_log (id INT AUTO_INCREMENT PRIMARY KEY, msg VARCHAR(100))");

        PitfallService service = context.getBean(PitfallService.class);

        // 场景 1：同类自调用（this.xxx 绕过代理）
        runCase(jdbcTemplate, "场景 1-A【失效】同类 this 自调用", () -> service.selfInvokeFail());
        runCase(jdbcTemplate, "场景 1-B【修复】通过 @Lazy 注入自身代理调用", () -> service.selfInvokeFixed());

        // 场景 2：抛出受检异常（Checked Exception）
        runCase(jdbcTemplate, "场景 2-A【失效】抛受检异常默认不回滚", () -> service.checkedExceptionFail());
        runCase(jdbcTemplate, "场景 2-B【修复】配置 rollbackFor = Exception.class", () -> service.checkedExceptionFixed());

        // 场景 3：catch 吞掉异常未重抛
        runCase(jdbcTemplate, "场景 3-A【失效】try-catch 吞掉异常", () -> service.swallowExceptionFail());
        runCase(jdbcTemplate, "场景 3-B【修复】catch 中手动标记回滚 setRollbackOnly", () -> service.swallowExceptionFixed());

        // 场景 4：非 public 方法加 @Transactional（包级私有/protected/private 均默认不生效）
        runCase(jdbcTemplate, "场景 4【失效】非 public 方法加 @Transactional", () -> service.packagePrivateTxFail());

        context.close();
    }

    private static void runCase(JdbcTemplate jdbcTemplate, String title, ThrowingAction action) {
        jdbcTemplate.execute("DELETE FROM t_pitfall_log");
        System.out.println("\n====== " + title + " ======");
        try {
            action.execute();
        } catch (Throwable e) {
            System.out.println("捕获异常: " + e.getClass().getSimpleName() + " - " + e.getMessage());
        }
        List<String> rows = jdbcTemplate.queryForList("SELECT msg FROM t_pitfall_log", String.class);
        System.out.println("数据库残留记录（空=[] 表示回滚成功，非空表示事务失效）: " + rows);
    }

    @FunctionalInterface
    interface ThrowingAction {
        void execute() throws Throwable;
    }

    @Configuration
    @ComponentScan(basePackageClasses = TransactionPitfallsDemo.class)
    @EnableTransactionManagement
    static class AppConfig {
        @Bean
        public DataSource dataSource() {
            DriverManagerDataSource ds = new DriverManagerDataSource();
            ds.setDriverClassName("org.h2.Driver");
            ds.setUrl("jdbc:h2:mem:tx_pitfall_db;DB_CLOSE_DELAY=-1");
            ds.setUsername("sa");
            ds.setPassword("");
            return ds;
        }

        @Bean
        public PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        public JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }

    @Service
    static class PitfallService {

        @Autowired
        private JdbcTemplate jdbcTemplate;

        // 经典修复方式之一：@Lazy 注入自身代理（另一种方式是拆 Service 或 AopContext.currentProxy()）
        @Lazy
        @Autowired
        private PitfallService self;

        // ---------- 场景 1：自调用 ----------

        public void selfInvokeFail() {
            // 直接 this 调用目标对象方法，完全绕过 Spring 事务代理
            this.insertAndThrowRuntime("1A-自调用插入（未走代理，已自动提交）");
        }

        public void selfInvokeFixed() {
            // 通过代理对象调用，正确进入 TransactionInterceptor
            self.insertAndThrowRuntime("1B-通过代理调用（应回滚）");
        }

        @Transactional
        public void insertAndThrowRuntime(String msg) {
            jdbcTemplate.update("INSERT INTO t_pitfall_log(msg) VALUES (?)", msg);
            throw new RuntimeException("模拟运行时异常");
        }

        // ---------- 场景 2：受检异常 ----------

        @Transactional
        public void checkedExceptionFail() throws Exception {
            jdbcTemplate.update("INSERT INTO t_pitfall_log(msg) VALUES (?)", "2A-受检异常记录（默认不回滚）");
            throw new Exception("模拟 Checked Exception");
        }

        @Transactional(rollbackFor = Exception.class)
        public void checkedExceptionFixed() throws Exception {
            jdbcTemplate.update("INSERT INTO t_pitfall_log(msg) VALUES (?)", "2B-指定rollbackFor（应回滚）");
            throw new Exception("模拟 Checked Exception");
        }

        // ---------- 场景 3：吞掉异常 ----------

        @Transactional
        public void swallowExceptionFail() {
            try {
                jdbcTemplate.update("INSERT INTO t_pitfall_log(msg) VALUES (?)", "3A-异常被吞掉（事务以为正常结束，直接提交）");
                throw new RuntimeException("内部异常");
            } catch (RuntimeException e) {
                System.out.println("业务代码自己吞掉了异常: " + e.getMessage());
            }
        }

        @Transactional
        public void swallowExceptionFixed() {
            try {
                jdbcTemplate.update("INSERT INTO t_pitfall_log(msg) VALUES (?)", "3B-手动标记回滚（应回滚）");
                throw new RuntimeException("内部异常");
            } catch (RuntimeException e) {
                System.out.println("捕获异常后显式标记事务回滚");
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            }
        }

        // ---------- 场景 4：非 public 方法 ----------

        @Transactional
        void packagePrivateTxFail() {
            // AnnotationTransactionAttributeSource 默认 publicMethodsOnly = true，非 public 直接跳过事务
            jdbcTemplate.update("INSERT INTO t_pitfall_log(msg) VALUES (?)", "4-非public方法（不开启事务，已自动提交）");
            throw new RuntimeException("模拟非public方法运行时异常");
        }
    }
}

