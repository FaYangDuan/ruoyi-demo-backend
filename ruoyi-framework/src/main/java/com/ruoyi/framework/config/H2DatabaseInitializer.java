package com.ruoyi.framework.config;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import com.alibaba.druid.pool.DruidDataSource;

/**
 * 嵌入式 H2 数据库启动自动初始化器（在 DataSource 构建阶段执行，早于所有 Service @PostConstruct）
 *
 * @author ruoyi
 */
public final class H2DatabaseInitializer
{
    private static final Logger log = LoggerFactory.getLogger(H2DatabaseInitializer.class);

    private H2DatabaseInitializer()
    {
    }

    public static void initializeIfH2(DruidDataSource dataSource)
    {
        String url = dataSource.getUrl();
        if (url == null || !url.toLowerCase().startsWith("jdbc:h2:"))
        {
            return;
        }
        try (Connection conn = dataSource.getConnection())
        {
            registerMysqlAliases(conn);
            if (!tableExists(conn, "sys_user"))
            {
                log.info("Initializing embedded H2 schema and seed data for {}", url);
                executeScript(conn, "db/schema-h2.sql");
                executeScript(conn, "db/data-h2.sql");
                log.info("Embedded H2 initialization completed.");
            }
        }
        catch (Exception e)
        {
            throw new IllegalStateException("Failed to initialize embedded H2 database: " + e.getMessage(), e);
        }
    }

    private static void registerMysqlAliases(Connection conn) throws Exception
    {
        try (Statement stmt = conn.createStatement())
        {
            stmt.execute("CREATE ALIAS IF NOT EXISTS DATE_FORMAT FOR \"com.ruoyi.framework.config.H2MysqlFunctions.dateFormat\"");
            stmt.execute("CREATE ALIAS IF NOT EXISTS FIND_IN_SET FOR \"com.ruoyi.framework.config.H2MysqlFunctions.findInSet\"");
        }
    }

    private static boolean tableExists(Connection conn, String tableName) throws Exception
    {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = '" + tableName.toLowerCase() + "'"))
        {
            return rs.next() && rs.getInt(1) > 0;
        }
    }

    private static void executeScript(Connection conn, String classpathLocation)
    {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        if (!resource.exists())
        {
            throw new IllegalStateException("Missing H2 init script on classpath: " + classpathLocation);
        }
        ScriptUtils.executeSqlScript(conn, new EncodedResource(resource, StandardCharsets.UTF_8));
    }
}
