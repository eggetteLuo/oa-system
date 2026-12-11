package com.eggetteluo.oasystem

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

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
    runApplication<OaSystemApplication>(*args)
}
