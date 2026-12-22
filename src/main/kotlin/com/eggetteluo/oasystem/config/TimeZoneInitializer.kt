package com.eggetteluo.oasystem.config

import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import java.time.ZoneId
import java.util.TimeZone

/**
 * 系统时区初始化器
 *
 * 在 Spring 容器创建 Bean 之前，从配置项 app.timezone 读取时区并设置为 JVM 默认时区，
 * 确保 Hibernate 审计时间、LocalDateTime.now() 以及 @Scheduled 定时任务使用同一时区。
 */
class TimeZoneInitializer : ApplicationContextInitializer<ConfigurableApplicationContext> {

    override fun initialize(applicationContext: ConfigurableApplicationContext) {
        val timezone = applicationContext.environment
            .getProperty("app.timezone", "Asia/Singapore")

        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(timezone)))
    }

}
