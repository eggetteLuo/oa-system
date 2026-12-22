package com.eggetteluo.oasystem

import com.eggetteluo.oasystem.config.TimeZoneInitializer
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.builder.SpringApplicationBuilder

/**
 * OA 系统启动类
 */
@SpringBootApplication
class OaSystemApplication

/**
 * 应用启动入口
 *
 * @param args 启动参数
 */
fun main(args: Array<String>) {
    SpringApplicationBuilder(OaSystemApplication::class.java)
        .initializers(TimeZoneInitializer())
        .run(*args)
}
