package com.eggetteluo.oasystem.auth.service

import com.eggetteluo.oasystem.auth.principal.LoginUserPrincipal
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * 当前用户服务
 *
 * 统一提供当前认证用户的身份信息
 */
@Service
class CurrentUserService {

    /**
     * 获取当前登录用户
     */
    fun getCurrentUser(): LoginUserPrincipal {
        val authentication = SecurityContextHolder.getContext().authentication

        // 检查是否完成身份认证
        if (authentication == null || !authentication.isAuthenticated || authentication is AnonymousAuthenticationToken) {
            throw IllegalStateException("当前请求尚未完成身份认证")
        }

        // 获取自定义用户信息
        return authentication.principal as? LoginUserPrincipal
            ?: throw IllegalStateException("当前认证信息不是有效的 LoginUserPrincipal")
    }

    /**
     * 获取当前用户 ID
     */
    fun getCurrentUserId(): UUID {
        return getCurrentUser().userId
    }

    /**
     * 获取当前用户角色 ID
     */
    fun getCurrentRoleId(): UUID {
        return getCurrentUser().roleId
    }

    /**
     * 获取当前用户角色编码
     */
    fun getCurrentRoleCode(): String {
        return getCurrentUser().roleCode
    }

    /**
     * 获取当前用户所属部门 ID
     */
    fun getCurrentDepartmentId(): UUID {
        return getCurrentUser().departmentId
    }


}