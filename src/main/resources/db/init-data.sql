-- ==========================================
-- OA System Initial Data
-- Database: PostgreSQL
-- ==========================================

-- 1. 初始化标记表
-- 只用于防止每次应用启动时重复初始化基础数据

CREATE TABLE IF NOT EXISTS sys_initialization_record
(
    initialization_key
    VARCHAR
(
    100
) PRIMARY KEY,
    initialized_at TIMESTAMP
(
    6
) NOT NULL
    );


-- ==========================================
-- 2. 初始化四个默认角色
-- ==========================================

INSERT INTO sys_role (id,
                      code,
                      name,
                      description,
                      enabled,
                      built_in,
                      created_at,
                      updated_at)
SELECT gen_random_uuid(),
       v.code,
       v.name,
       v.description,
       TRUE,
       TRUE,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM (VALUES ('ADMIN', '超级管理员', '拥有系统全部管理权限'),
             ('HR', '人事专员', '负责人事管理相关工作'),
             ('MANAGER', '部门经理', '负责部门管理相关工作'),
             ('EMPLOYEE', '普通员工', '系统普通员工角色')) AS v(code, name, description)
WHERE NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_BASE_DATA_V1') ON CONFLICT (code) DO NOTHING;


-- ==========================================
-- 3. 初始化 16 个系统预置权限
-- ==========================================

INSERT INTO sys_permission (id,
                            code,
                            name,
                            description,
                            enabled,
                            built_in,
                            created_at,
                            updated_at)
SELECT gen_random_uuid(),
       v.code,
       v.name,
       v.description,
       TRUE,
       TRUE,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM (VALUES ('user:create', '创建用户', '允许创建系统用户'),
             ('user:read', '查看用户', '允许查看系统用户信息'),
             ('user:update', '修改用户', '允许修改系统用户信息'),
             ('user:delete', '删除用户', '允许删除系统用户'),
             ('user:profile:read', '查看个人资料', '允许查看当前登录用户的个人资料'),

             ('department:create', '创建部门', '允许创建部门'),
             ('department:read', '查看部门', '允许查看部门信息'),
             ('department:update', '修改部门', '允许修改部门'),
             ('department:delete', '删除部门', '允许删除部门'),

             ('role:create', '创建角色', '允许创建系统角色'),
             ('role:read', '查看角色', '允许查看系统角色'),
             ('role:update', '修改角色', '允许修改系统角色'),
             ('role:delete', '删除角色', '允许删除系统角色'),

             ('permission:read', '查看权限', '允许查看系统权限'),
             ('role:permission:read', '查看角色权限', '允许查看角色已分配的权限'),
             ('role:permission:assign', '分配角色权限', '允许为角色分配或修改权限')) AS v(code, name, description)
WHERE NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_BASE_DATA_V1') ON CONFLICT (code) DO NOTHING;


-- ==========================================
-- 4. 初始化系统管理部
-- ==========================================

INSERT INTO sys_department (id,
                            name,
                            description,
                            sort_order,
                            leader_id,
                            enabled,
                            parent_id,
                            created_at,
                            updated_at)
SELECT '00000000-0000-0000-0000-000000000001',
       '系统管理部',
       '系统默认管理部门',
       0,
       NULL,
       TRUE,
       NULL,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP WHERE NOT EXISTS (
    SELECT 1
    FROM sys_initialization_record
    WHERE initialization_key = 'OA_BASE_DATA_V1'
)
ON CONFLICT (id) DO NOTHING;


-- ==========================================
-- 5. 初始化角色与权限关联
-- ==========================================

WITH role_permission_codes(role_code, permission_code) AS (

    -- HR：人事专员
    VALUES ('HR', 'user:create'),
           ('HR', 'user:read'),
           ('HR', 'user:update'),
           ('HR', 'department:read'),

           -- MANAGER：部门经理
           ('MANAGER', 'user:read'),
           ('MANAGER', 'department:read'),

           -- EMPLOYEE：普通员工
           ('EMPLOYEE', 'user:profile:read')),

-- ADMIN 拥有所有启用的系统内置权限
     all_role_permissions AS (SELECT 'ADMIN' AS role_code,
                                     p.code  AS permission_code
                              FROM sys_permission p
                              WHERE p.built_in = TRUE
                                AND p.enabled = TRUE

                              UNION ALL

                              SELECT role_code,
                                     permission_code
                              FROM role_permission_codes)

INSERT
INTO sys_role_permission (
    id,
    role_id,
    permission_id,
    created_at,
    updated_at
)
SELECT gen_random_uuid(),
       r.id,
       p.id,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM all_role_permissions rp
         JOIN sys_role r
              ON r.code = rp.role_code
         JOIN sys_permission p
              ON p.code = rp.permission_code
WHERE r.enabled = TRUE
  AND p.enabled = TRUE
  AND NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_BASE_DATA_V1')
    ON CONFLICT (role_id, permission_id) DO NOTHING;


-- ==========================================
-- 6. 标记基础数据初始化完成
-- ==========================================

INSERT INTO sys_initialization_record (initialization_key,
                                       initialized_at)
VALUES ('OA_BASE_DATA_V1',
        LOCALTIMESTAMP) ON CONFLICT (initialization_key) DO NOTHING;


-- ==========================================
-- 7. 第二批初始化：用户角色分配权限
-- 用户与角色改为多对多后新增的两个权限编码
-- 使用独立标记，避免被 V1 的完成标记跳过
-- ==========================================

INSERT INTO sys_permission (id,
                            code,
                            name,
                            description,
                            enabled,
                            built_in,
                            created_at,
                            updated_at)
SELECT gen_random_uuid(),
       v.code,
       v.name,
       v.description,
       TRUE,
       TRUE,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM (VALUES ('user:role:read', '查看用户角色', '允许查看用户已绑定的角色'),
             ('user:role:assign', '分配用户角色', '允许为用户分配或修改角色')) AS v(code, name, description)
WHERE NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_BASE_DATA_V2')
ON CONFLICT (code) DO NOTHING;


WITH role_permission_codes(role_code, permission_code) AS (
    VALUES ('ADMIN', 'user:role:read'),
           ('ADMIN', 'user:role:assign'),

           -- HR：人事专员，负责员工角色调整
           ('HR', 'user:role:read'),
           ('HR', 'user:role:assign'))
INSERT
INTO sys_role_permission (
    id,
    role_id,
    permission_id,
    created_at,
    updated_at
)
SELECT gen_random_uuid(),
       r.id,
       p.id,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM role_permission_codes rp
         JOIN sys_role r
              ON r.code = rp.role_code
         JOIN sys_permission p
              ON p.code = rp.permission_code
WHERE r.enabled = TRUE
  AND p.enabled = TRUE
  AND NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_BASE_DATA_V2')
    ON CONFLICT (role_id, permission_id) DO NOTHING;


INSERT INTO sys_initialization_record (initialization_key,
                                       initialized_at)
VALUES ('OA_BASE_DATA_V2',
        LOCALTIMESTAMP) ON CONFLICT (initialization_key) DO NOTHING;


-- ==========================================
-- 8. 第三批初始化：考勤模块权限
-- 使用独立标记，避免被之前的完成标记跳过
-- ==========================================

INSERT INTO sys_permission (id,
                            code,
                            name,
                            description,
                            enabled,
                            built_in,
                            created_at,
                            updated_at)
SELECT gen_random_uuid(),
       v.code,
       v.name,
       v.description,
       TRUE,
       TRUE,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM (VALUES ('attendance:check-in', '上班打卡', '允许进行上班打卡'),
             ('attendance:check-out', '下班打卡', '允许进行下班打卡'),
             ('attendance:read:self', '查看本人考勤', '允许查看本人今日考勤'),
             ('attendance:read', '查看考勤记录', '允许查看指定用户的考勤记录'),
             ('attendance:statistics', '查看考勤统计', '允许查看指定用户的月度考勤统计')) AS v(code, name, description)
WHERE NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_PERMISSIONS_V1')
ON CONFLICT (code) DO NOTHING;


WITH role_permission_codes(role_code, permission_code) AS (
    VALUES ('ADMIN', 'attendance:check-in'),
           ('ADMIN', 'attendance:check-out'),
           ('ADMIN', 'attendance:read:self'),
           ('ADMIN', 'attendance:read'),
           ('ADMIN', 'attendance:statistics'),

           ('HR', 'attendance:check-in'),
           ('HR', 'attendance:check-out'),
           ('HR', 'attendance:read:self'),
           ('HR', 'attendance:read'),
           ('HR', 'attendance:statistics'),

           ('MANAGER', 'attendance:check-in'),
           ('MANAGER', 'attendance:check-out'),
           ('MANAGER', 'attendance:read:self'),
           ('MANAGER', 'attendance:read'),

           ('EMPLOYEE', 'attendance:check-in'),
           ('EMPLOYEE', 'attendance:check-out'),
           ('EMPLOYEE', 'attendance:read:self')
)
INSERT
INTO sys_role_permission (
    id,
    role_id,
    permission_id,
    created_at,
    updated_at
)
SELECT gen_random_uuid(),
       r.id,
       p.id,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM role_permission_codes rp
         JOIN sys_role r
              ON r.code = rp.role_code
         JOIN sys_permission p
              ON p.code = rp.permission_code
WHERE r.enabled = TRUE
  AND p.enabled = TRUE
  AND NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_PERMISSIONS_V1')
    ON CONFLICT (role_id, permission_id) DO NOTHING;


INSERT INTO sys_initialization_record (initialization_key,
                                       initialized_at)
VALUES ('OA_ATTENDANCE_PERMISSIONS_V1',
        LOCALTIMESTAMP) ON CONFLICT (initialization_key) DO NOTHING;


-- ==========================================
-- 9. 第四批初始化：HR 手动修改考勤权限
-- 使用独立标记，避免被之前的完成标记跳过
-- ==========================================

INSERT INTO sys_permission (id,
                            code,
                            name,
                            description,
                            enabled,
                            built_in,
                            created_at,
                            updated_at)
SELECT gen_random_uuid(),
       v.code,
       v.name,
       v.description,
       TRUE,
       TRUE,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM (VALUES ('attendance:adjust', '修改员工考勤', '允许 HR 手动修改指定员工的考勤记录')) AS v(code, name, description)
WHERE NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_ADJUST_PERMISSION_V1')
ON CONFLICT (code) DO NOTHING;


WITH role_permission_codes(role_code, permission_code) AS (
    VALUES ('ADMIN', 'attendance:adjust'),

           -- HR：人事专员，负责员工考勤修正
           ('HR', 'attendance:adjust')
)
INSERT
INTO sys_role_permission (
    id,
    role_id,
    permission_id,
    created_at,
    updated_at
)
SELECT gen_random_uuid(),
       r.id,
       p.id,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM role_permission_codes rp
         JOIN sys_role r
              ON r.code = rp.role_code
         JOIN sys_permission p
              ON p.code = rp.permission_code
WHERE r.enabled = TRUE
  AND p.enabled = TRUE
  AND NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_ADJUST_PERMISSION_V1')
    ON CONFLICT (role_id, permission_id) DO NOTHING;


INSERT INTO sys_initialization_record (initialization_key,
                                       initialized_at)
VALUES ('OA_ATTENDANCE_ADJUST_PERMISSION_V1',
        LOCALTIMESTAMP) ON CONFLICT (initialization_key) DO NOTHING;


-- ==========================================
-- 10. 第五批初始化：员工补卡申请与审批权限
-- 使用独立标记，避免被之前的完成标记跳过
-- ==========================================

INSERT INTO sys_permission (id,
                            code,
                            name,
                            description,
                            enabled,
                            built_in,
                            created_at,
                            updated_at)
SELECT gen_random_uuid(),
       v.code,
       v.name,
       v.description,
       TRUE,
       TRUE,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM (VALUES ('attendance:request:create', '提交补卡申请', '允许员工提交本人补卡申请'),
             ('attendance:request:read:self', '查看本人补卡申请', '允许查看本人提交的补卡申请'),
             ('attendance:request:cancel', '撤销补卡申请', '允许撤销本人待审批的补卡申请'),
             ('attendance:request:review', '初审补卡申请', '允许部门经理对补卡申请进行初审'),
             ('attendance:request:approve', '终审补卡申请', '允许 HR 对补卡申请进行终审')) AS v(code, name, description)
WHERE NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_REQUEST_PERMISSIONS_V1')
ON CONFLICT (code) DO NOTHING;


WITH role_permission_codes(role_code, permission_code) AS (
    VALUES ('ADMIN', 'attendance:request:create'),
           ('ADMIN', 'attendance:request:read:self'),
           ('ADMIN', 'attendance:request:cancel'),
           ('ADMIN', 'attendance:request:review'),
           ('ADMIN', 'attendance:request:approve'),

           -- HR：人事专员，负责补卡终审
           ('HR', 'attendance:request:create'),
           ('HR', 'attendance:request:read:self'),
           ('HR', 'attendance:request:cancel'),
           ('HR', 'attendance:request:approve'),

           -- MANAGER：部门经理，负责本部门补卡初审
           ('MANAGER', 'attendance:request:create'),
           ('MANAGER', 'attendance:request:read:self'),
           ('MANAGER', 'attendance:request:cancel'),
           ('MANAGER', 'attendance:request:review'),

           -- EMPLOYEE：普通员工，可提交、查看和撤销本人申请
           ('EMPLOYEE', 'attendance:request:create'),
           ('EMPLOYEE', 'attendance:request:read:self'),
           ('EMPLOYEE', 'attendance:request:cancel')
)
INSERT
INTO sys_role_permission (
    id,
    role_id,
    permission_id,
    created_at,
    updated_at
)
SELECT gen_random_uuid(),
       r.id,
       p.id,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM role_permission_codes rp
         JOIN sys_role r
              ON r.code = rp.role_code
         JOIN sys_permission p
              ON p.code = rp.permission_code
WHERE r.enabled = TRUE
  AND p.enabled = TRUE
  AND NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_REQUEST_PERMISSIONS_V1')
    ON CONFLICT (role_id, permission_id) DO NOTHING;


INSERT INTO sys_initialization_record (initialization_key,
                                       initialized_at)
VALUES ('OA_ATTENDANCE_REQUEST_PERMISSIONS_V1',
        LOCALTIMESTAMP) ON CONFLICT (initialization_key) DO NOTHING;


-- ==========================================
-- 11. 补卡审批状态扩展
-- Hibernate 建表生成的枚举检查约束不包含新增的 PENDING_HR，需要重建
-- ==========================================

ALTER TABLE att_attendance_adjustment
    DROP CONSTRAINT IF EXISTS att_attendance_adjustment_status_check;

ALTER TABLE att_attendance_adjustment
    ADD CONSTRAINT att_attendance_adjustment_status_check
        CHECK (status IN ('PENDING', 'PENDING_HR', 'APPROVED', 'REJECTED', 'CANCELLED'));


-- ==========================================
-- 12. 补卡初审权限与数据范围分离
-- 初审功能权限开放给所有标准角色，具体可初审哪些申请由部门 leader_id 决定
-- 使用独立标记，避免被之前的完成标记跳过
-- ==========================================

UPDATE sys_permission
SET name        = '初审补卡申请',
    description = '允许查看并初审本人负责部门员工的补卡申请',
    updated_at  = LOCALTIMESTAMP
WHERE code = 'attendance:request:review'
  AND NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_REQUEST_LEADER_REVIEW_V1');


WITH role_permission_codes(role_code, permission_code) AS (
    VALUES ('HR', 'attendance:request:review'),
           ('EMPLOYEE', 'attendance:request:review')
)
INSERT
INTO sys_role_permission (
    id,
    role_id,
    permission_id,
    created_at,
    updated_at
)
SELECT gen_random_uuid(),
       r.id,
       p.id,
       LOCALTIMESTAMP,
       LOCALTIMESTAMP
FROM role_permission_codes rp
         JOIN sys_role r
              ON r.code = rp.role_code
         JOIN sys_permission p
              ON p.code = rp.permission_code
WHERE r.enabled = TRUE
  AND p.enabled = TRUE
  AND NOT EXISTS (SELECT 1
                  FROM sys_initialization_record
                  WHERE initialization_key = 'OA_ATTENDANCE_REQUEST_LEADER_REVIEW_V1')
    ON CONFLICT (role_id, permission_id) DO NOTHING;


INSERT INTO sys_initialization_record (initialization_key,
                                       initialized_at)
VALUES ('OA_ATTENDANCE_REQUEST_LEADER_REVIEW_V1',
        LOCALTIMESTAMP) ON CONFLICT (initialization_key) DO NOTHING;
