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