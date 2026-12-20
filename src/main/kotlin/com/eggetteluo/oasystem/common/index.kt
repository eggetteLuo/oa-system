package com.eggetteluo.oasystem.common

import com.eggetteluo.oasystem.common.response.ApiResponse

class Index {

    fun main() {
        val a = ApiResponse(200, "操作成功", null)
        val b = ApiResponse.success(
            data = null,
            message =  "登录成功"
        )
    }

}