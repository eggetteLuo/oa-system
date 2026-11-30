package com.eggetteluo.oasystem.datascope.enums

/**
 * 数据权限范围
 */
enum class DataScopeType {

    /**
     * 全部数据
     */
    ALL,

    /**
     * 当前用户负责的部门及所有下级部门
     */
    MANAGED_DEPARTMENTS,

    /**
     * 仅当前用户自己的数据
     */
    SELF

}