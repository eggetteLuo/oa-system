package com.eggetteluo.oasystem.department.service

import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.department.dto.CreateDeptRequest
import com.eggetteluo.oasystem.department.dto.DepartmentTreeResponse
import com.eggetteluo.oasystem.department.dto.DeptResponse
import com.eggetteluo.oasystem.department.dto.UpdateDeptLeaderRequest
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.department.entity.DepartmentEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.transaction.annotation.Transactional
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * 部门服务
 *
 * 部门通过 parentId 自关联组成树，列表查询会一并带出上级部门名称。
 */
@Service
class DepartmentService(
    private val departmentRepository: DepartmentRepository,
    private val userRepository: UserRepository
) {

    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * 创建部门
     *
     * @param request 创建部门请求
     * @return 新建部门信息，包含上级部门名称
     */
    @Transactional
    fun createDept(request: CreateDeptRequest): DeptResponse {
        val parentDept = request.parentId?.let {
            departmentRepository.findById(it).orElseThrow { BusinessException(404, "上级部门不存在") }
        }

        val dept = DepartmentEntity(
            name = request.name,
            parentId = request.parentId,
            description = request.description,
            sortOrder = request.sortOrder ?: 0
        )
        val saved = departmentRepository.save(dept)

        return DeptResponse(
            id = saved.id!!,
            name = saved.name,
            leaderId = saved.leaderId,
            parentId = saved.parentId,
            parentName = parentDept?.name
        )
    }

    /**
     * 修改部门负责人
     *
     * leaderId 为空时解除负责人；不为空时校验负责人账号存在、未删除且处于启用状态。
     *
     * @param id 部门 ID
     * @param request 修改负责人请求
     * @return 更新后的部门信息
     */
    @Transactional
    fun updateLeader(id: UUID, request: UpdateDeptLeaderRequest): DeptResponse {
        val dept = departmentRepository.findByIdOrNull(id)
            ?.takeIf { it.deletedAt == null }
            ?: throw BusinessException(404, "部门不存在")

        request.leaderId?.let { leaderId ->
            val leader = userRepository.findByIdOrNull(leaderId)
                ?.takeIf { it.deletedAt == null }
                ?: throw BusinessException(404, "负责人不存在")

            if (leader.status != UserStatus.ACTIVE) {
                throw BusinessException(400, "负责人已停用，不能设为部门负责人")
            }
        }

        dept.leaderId = request.leaderId
        val saved = departmentRepository.saveAndFlush(dept)

        val parentName = saved.parentId?.let {
            departmentRepository.findById(it).orElse(null)?.name
        }

        return DeptResponse(
            id = saved.id!!,
            name = saved.name,
            leaderId = saved.leaderId,
            parentId = saved.parentId,
            parentName = parentName
        )
    }

    /**
     * 查询全量部门
     *
     * 返回平铺列表，按排序号和名称升序排列，每个部门带上上级部门名称。
     *
     * @return 部门列表
     */
    fun getAllDepts(): List<DeptResponse> {
        val list = departmentRepository.findAllByOrderBySortOrderAscNameAsc()
        if (list.isEmpty()) return emptyList()

        val nameMap: Map<UUID, String> = list.associate { it.id!! to it.name }

        return list.map { dept ->
            DeptResponse(
                id = dept.id!!,
                name = dept.name,
                leaderId = dept.leaderId,
                parentId = dept.parentId,
                parentName = dept.parentId?.let { nameMap[it] }
            )
        }
    }

    /**
     * 根据 ID 查询部门详情
     *
     * @param id 部门 ID
     * @return 部门信息，包含上级部门名称
     */
    fun getDeptById(id: UUID): DeptResponse {
        val dept = departmentRepository.findById(id)
            .orElseThrow { BusinessException(404, "部门不存在") }
        val parentName = dept.parentId?.let {
            departmentRepository.findById(it).orElse(null)?.name
        }
        return DeptResponse(
            id = dept.id!!,
            name = dept.name,
            leaderId = dept.leaderId,
            parentId = dept.parentId,
            parentName = parentName
        )
    }

    /**
     * 获取部门树
     *
     * 一次性查出全部部门后在内存中组装父子关系，并做环检测，
     * 发现 parentId 互相指向时直接报错，避免前端无限递归。
     *
     * @return 顶级部门列表，子部门挂在 children 中
     */
    @Transactional(readOnly = true)
    fun getDepartmentTree(): List<DepartmentTreeResponse> {
        // 查询所有部门
        val list = departmentRepository.findAllByOrderBySortOrderAscNameAsc()
        if (list.isEmpty()) return emptyList()

        // 建立 id 索引
        val voMap: Map<UUID, DepartmentTreeResponse> = list.associate { dept ->
            dept.id!! to DepartmentTreeResponse(
                id = dept.id!!,
                name = dept.name,
                description = dept.description,
                parentId = dept.parentId,
                sortOrder = dept.sortOrder,
                leaderId = dept.leaderId
            )
        }

        // 挂载父子关系
        val roots = mutableListOf<DepartmentTreeResponse>()
        for (vo in voMap.values) {
            val pid = vo.parentId
            if (pid == null || pid !in voMap) {
                roots.add(vo)
            } else {
                voMap[pid]!!.children.add(vo)
            }
        }

        // 环检测
        val reachable = mutableSetOf<UUID>()
        /**
         * 递归标记从根节点可达的节点
         *
         * 用于检测部门数据中的循环引用。
         *
         * @param node 当前节点
         */
        fun mark(node: DepartmentTreeResponse) {
            if (!reachable.add(node.id)) return
            node.children.forEach { mark(it) }
        }
        roots.forEach { mark(it) }

        val cyclic = voMap.values.filter { it.id !in reachable }
        if (cyclic.isNotEmpty()) {
            log.error("检测到部门循环引用，节点: {}", cyclic.map { it.id })
            throw BusinessException(401, "部门数据存在循环引用，请检查 parentId 配置")
        }

        // 同级再排一次，保证 children 顺序稳定
        /**
         * 递归排序同级节点
         *
         * 按排序号升序、名称升序排列，保证树的展示顺序稳定。
         *
         * @param nodes 待排序的节点列表
         */
        fun sortRecursively(nodes: MutableList<DepartmentTreeResponse>) {
            nodes.sortWith(compareBy({ it.sortOrder }, { it.name }))
            nodes.forEach { sortRecursively(it.children) }
        }
        sortRecursively(roots)

        return roots
    }

}