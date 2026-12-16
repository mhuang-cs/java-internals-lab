package com.demo.spring.tx;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.List;

/**
 * 专题 4：声明式事务代理执行链路、异常回滚与传播行为（REQUIRED vs REQUIRES_NEW）
 * 推荐断点：
 *   1. TransactionInterceptor#invoke                          -> 事务 AOP 拦截总入口
 *   2. TransactionAspectSupport#invokeWithinTransaction       -> 核心模板方法（开事务 -> 执行业务 -> 异常回滚 / 正常提交）
 *   3. AbstractPlatformTransactionManager#getTransaction      -> 观察事务开启与 handleExistingTransaction 传播判断
 *   4. AbstractPlatformTransactionManager#suspend / resume    -> 观察 REQUIRES_NEW 挂起外层连接与恢复外层连接
 *   5. TransactionAspectSupport#completeTransactionAfterThrowing -> 观察异常类型匹配与 rollback 触发
 */
public class TransactionDebugDemo {

    public static void main(String[] args) {
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(AppConfig.class);

        JdbcTemplate jdbcTemplate = context.getBean(JdbcTemplate.class);
        jdbcTemplate.execute("CREATE TABLE t_log (id INT AUTO_INCREMENT PRIMARY KEY, msg VARCHAR(100))");

        OuterTxService outerTxService = context.getBean(OuterTxService.class);
        System.out.println("OuterTxService 实际类型: " + outerTxService.getClass().getName());

        try {
            outerTxService.outerRequiredThenThrow();
        } catch (RuntimeException e) {
            System.out.println("[捕获外层异常] " + e.getMessage());
        }

        // 验证结果：外层 REQUIRED 回滚，内层 REQUIRES_NEW 已独立提交保留
        List<String> rows = jdbcTemplate.queryForList("SELECT msg FROM t_log", String.class);
        System.out.println("最终数据库留存记录: " + rows);

        context.close();
    }

    @Configuration
    @ComponentScan(basePackageClasses = TransactionDebugDemo.class)
    @EnableTransactionManagement
    static class AppConfig {
        @Bean
        public DataSource dataSource() {
            DriverManagerDataSource ds = new DriverManagerDataSource();
            ds.setDriverClassName("org.h2.Driver");
            ds.setUrl("jdbc:h2:mem:tx_debug_db;DB_CLOSE_DELAY=-1");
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
    static class OuterTxService {
        @Autowired
        private JdbcTemplate jdbcTemplate;
        @Autowired
        private InnerTxService innerTxService;

        @Transactional(propagation = Propagation.REQUIRED)
        public void outerRequiredThenThrow() {
            jdbcTemplate.update("INSERT INTO t_log(msg) VALUES (?)", "1-外层REQUIRED记录（应回滚）");
            System.out.println("[外层事务] 已插入外层记录，准备调用内层 REQUIRES_NEW...");

            innerTxService.innerRequiresNewCommit();

            System.out.println("[外层事务] 抛出 RuntimeException 触发外层回滚");
            throw new RuntimeException("模拟外层业务异常");
        }
    }

    @Service
    static class InnerTxService {
        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void innerRequiresNewCommit() {
            jdbcTemplate.update("INSERT INTO t_log(msg) VALUES (?)", "2-内层REQUIRES_NEW记录（应提交保留）");
            System.out.println("[内层事务] REQUIRES_NEW 插入完成，独立提交");
        }
    }
}

