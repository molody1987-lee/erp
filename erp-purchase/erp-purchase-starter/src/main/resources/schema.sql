-- ERP 采购系统数据库表结构（参考 DDL，实际建表请按需执行）
CREATE TABLE IF NOT EXISTS t_purchase_order (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no      VARCHAR(64)  NOT NULL,
    supplier_name VARCHAR(128) NOT NULL,
    status        VARCHAR(32)  NOT NULL,
    created_at    DATETIME,
    updated_at    DATETIME,
    version       INT DEFAULT 0,
    deleted       TINYINT DEFAULT 0,
    UNIQUE KEY uk_order_no (order_no)
);
CREATE TABLE IF NOT EXISTS t_purchase_order_item (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id     BIGINT NOT NULL,
    product_id   BIGINT,
    product_name VARCHAR(128),
    quantity     INT,
    unit_price   DECIMAL(18, 2),
    KEY idx_order_id (order_id)
);

-- 诊断演示数据（幂等）
INSERT IGNORE INTO t_purchase_order (order_no, supplier_name, status, created_at, updated_at, version, deleted) VALUES
    ('PO-001', '华东供应商', 'SUBMITTED', '2026-11-22 10:00:00', '2026-11-22 10:00:00', 0, 0),
    ('PO-002', '上海供应商', 'SUBMITTED', '2026-11-21 10:00:00', '2026-11-21 10:00:00', 0, 0),
    ('PO-003', '苏州供应商', 'SUBMITTED', '2026-11-20 10:00:00', '2026-11-20 10:00:00', 0, 0),
    ('PO-004', '杭州供应商', 'SUBMITTED', '2026-11-19 10:00:00', '2026-11-19 10:00:00', 0, 0);

-- 诊断评估数据（幂等）：覆盖全部根因分支，供 agent 回归测试
INSERT IGNORE INTO t_purchase_order (order_no, supplier_name, status, created_at, updated_at, version, deleted) VALUES
    ('PO-101', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    ('PO-102', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    ('PO-103', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    ('PO-104', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    ('PO-105', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    ('PO-106', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    ('PO-107', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    ('PO-108', '评估供应商A', 'SUBMITTED', '2026-12-17 09:00:00', '2026-12-17 09:00:00', 0, 0),
    -- PO-109：正常签收场景。采购单状态域为 DRAFT/SUBMITTED/CANCELLED，不代表履约阶段，
    -- 到货判定由「物流到仓 + 仓库入库 + 供应商正常」决定，故此处保持 SUBMITTED
    ('PO-109', '评估供应商A', 'SUBMITTED', '2026-12-18 09:00:00', '2026-12-18 09:00:00', 0, 0);