package com.ruoyi.framework.config;

import java.sql.Connection;
import java.util.Properties;
import java.util.regex.Pattern;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.reflection.SystemMetaObject;

/**
 * MyBatis H2 方言适配拦截器：仅在底层数据库为 H2 时透明重写少量 MySQL 语法（sysdate()、cast(... as char)），
 * 确保原版 MyBatis *Mapper.xml 保持完整零改动。
 *
 * @author ruoyi
 */
@Intercepts({
    @Signature(type = StatementHandler.class, method = "prepare", args = { Connection.class, Integer.class })
})
public class H2MysqlDialectInterceptor implements Interceptor
{
    private static final Pattern SYSDATE_PATTERN = Pattern.compile("(?i)\\bsysdate\\s*\\(\\s*\\)");
    private static final Pattern CAST_AS_CHAR_PATTERN = Pattern.compile("(?i)\\bcast\\s*\\(([^)]+?)\\s+as\\s+char\\s*\\)");

    @Override
    public Object intercept(Invocation invocation) throws Throwable
    {
        Object[] args = invocation.getArgs();
        if (args != null && args.length > 0 && args[0] instanceof Connection)
        {
            Connection conn = (Connection) args[0];
            String product = conn.getMetaData() != null ? conn.getMetaData().getDatabaseProductName() : null;
            if (product != null && "H2".equalsIgnoreCase(product))
            {
                StatementHandler handler = (StatementHandler) invocation.getTarget();
                BoundSql boundSql = handler.getBoundSql();
                String originalSql = boundSql.getSql();
                if (originalSql != null)
                {
                    String rewritten = SYSDATE_PATTERN.matcher(originalSql).replaceAll("CURRENT_TIMESTAMP");
                    rewritten = CAST_AS_CHAR_PATTERN.matcher(rewritten).replaceAll("cast($1 as varchar)");
                    if (!rewritten.equals(originalSql))
                    {
                        MetaObject meta = SystemMetaObject.forObject(boundSql);
                        meta.setValue("sql", rewritten);
                    }
                }
            }
        }
        return invocation.proceed();
    }

    @Override
    public void setProperties(Properties properties)
    {
    }
}
