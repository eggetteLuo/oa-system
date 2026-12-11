package com.eggetteluo.oasystem.role.enums

/**
 * 数据权限范围
 *
 * 描述角色可以查看的数据边界，目前仅在角色上预留，尚未接入查询过滤。
 */
enum class DataScope {
    /**
     * 全部数据
     *
     * 通常对应 ADMIN、HR。
     */
    ALL,

    /**
     * 本部门及所有子部门
     *
     * 通常对应 MANAGER。
     */
    DEPT_AND_CHILD,

    /**
     * 仅本部门
     */
    DEPT,

    /**
     * 仅本人
     *
     * 通常对应 EMPLOYEE。
     */
    SELF,

    /**
     * 指定部门
     *
     * 具体范围需要额外配置。
     */
    CUSTOM
}
