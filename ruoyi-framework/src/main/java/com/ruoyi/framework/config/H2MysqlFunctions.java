package com.ruoyi.framework.config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/**
 * H2 MySQL 兼容自定义函数，保持原版 MyBatis XML 查询无需改动
 *
 * @author ruoyi
 */
public final class H2MysqlFunctions
{
    private H2MysqlFunctions()
    {
    }

    /**
     * 兼容 MySQL DATE_FORMAT(date, format)
     */
    public static String dateFormat(String dateVal, String mysqlFormat)
    {
        if (dateVal == null || dateVal.trim().isEmpty() || mysqlFormat == null)
        {
            return null;
        }
        LocalDateTime dt = parseDateTime(dateVal.trim());
        if (dt == null)
        {
            return null;
        }
        String javaPattern = mysqlFormat
                .replace("%Y", "yyyy")
                .replace("%y", "yy")
                .replace("%m", "MM")
                .replace("%d", "dd")
                .replace("%H", "HH")
                .replace("%i", "mm")
                .replace("%s", "ss");
        return dt.format(DateTimeFormatter.ofPattern(javaPattern));
    }

    /**
     * 兼容 MySQL FIND_IN_SET(str, strlist)
     */
    public static int findInSet(String target, String strList)
    {
        if (target == null || strList == null || strList.isEmpty())
        {
            return 0;
        }
        String needle = target.trim();
        String[] parts = strList.split(",");
        for (int i = 0; i < parts.length; i++)
        {
            if (needle.equals(parts[i].trim()))
            {
                return i + 1;
            }
        }
        return 0;
    }

    private static LocalDateTime parseDateTime(String raw)
    {
        try
        {
            if (raw.length() == 10)
            {
                return LocalDate.parse(raw).atStartOfDay();
            }
            if (raw.length() == 8 && raw.chars().allMatch(Character::isDigit))
            {
                return LocalDate.parse(raw, DateTimeFormatter.ofPattern("yyyyMMdd")).atStartOfDay();
            }
            String normalized = raw.replace(' ', 'T');
            if (normalized.contains("+") || normalized.endsWith("Z"))
            {
                return OffsetDateTime.parse(normalized).toLocalDateTime();
            }
            return LocalDateTime.parse(normalized);
        }
        catch (Exception e)
        {
            return null;
        }
    }
}
