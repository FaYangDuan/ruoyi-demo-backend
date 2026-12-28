package com.ruoyi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.system.domain.SysNotice;
import com.ruoyi.system.service.ISysConfigService;
import com.ruoyi.system.service.ISysNoticeService;
import com.ruoyi.system.service.ISysUserService;

/**
 * H2 嵌入式数据库初始化与公告/配置/账号核心集成测试
 */
@SpringBootTest(classes = RuoYiApplication.class)
class SysNoticeIntegrationTest
{
    @Autowired
    private ISysNoticeService noticeService;

    @Autowired
    private ISysConfigService configService;

    @Autowired
    private ISysUserService userService;

    @Test
    void shouldLoadSeedNoticesConfigAndDemoUserFromH2()
    {
        assertFalse(configService.selectCaptchaEnabled(), "演示环境默认应关闭图形验证码");

        List<SysNotice> notices = noticeService.selectNoticeList(new SysNotice());
        assertTrue(notices.size() >= 3, "初始化数据应包含预置通知公告");

        SysNotice notice1 = noticeService.selectNoticeById(1L);
        assertNotNull(notice1);
        assertEquals("新版本内容", notice1.getNoticeContent(), "notice_content 不应被 H2 截断");

        SysUser demoUser = userService.selectUserByUserName("demo_user");
        assertNotNull(demoUser, "应存在预置普通员工账号 demo_user");
        assertEquals("演示员工", demoUser.getNickName());
    }
}
