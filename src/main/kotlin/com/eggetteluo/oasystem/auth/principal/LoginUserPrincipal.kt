package com.eggetteluo.oasystem.auth.principal

import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import java.util.UUID

/**
 * 当前用户登录信息
 *
 * 保存用户身份、角色、部门以及权限信息
 */
class LoginUserPrincipal(

    /**
     * 用户 ID
     */
    val userId: UUID,

    /**
     * 用户账号
     */
    private val loginUsername: String,

    /**
     * 角色编码
     */
    val roleCode: String,

    /**
     * 角色 ID
     */
    val roleId: UUID,

    /**
     * 所属部门 ID
     */
    val departmentId: UUID,

    /**
     * 当前用户拥有的权限
     */
    private val grantedAuthorities: Collection<GrantedAuthority>

) : UserDetails {

    override fun getAuthorities(): Collection<GrantedAuthority> {
        return grantedAuthorities
    }

    override fun getPassword(): String {
        return ""
    }

    override fun getUsername(): String {
        return loginUsername
    }

    override fun isAccountNonExpired(): Boolean {
        return true
    }

    override fun isAccountNonLocked(): Boolean {
        return true
    }

    override fun isCredentialsNonExpired(): Boolean {
        return true
    }

    override fun isEnabled(): Boolean {
        return true
    }

}