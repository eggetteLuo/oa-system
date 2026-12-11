package com.eggetteluo.oasystem.user.enums

/**
 * 用户状态
 */
enum class UserStatus {
    /**
     * 正常，可以登录
     */
    ACTIVE,

    /**
     * 禁用，登录时返回 403
     */
    DISABLED,

    /**
     * 离职，按禁用处理
     */
    RESIGNED
}
