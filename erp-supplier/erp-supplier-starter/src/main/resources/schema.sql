-- ERP Supplier 供应商履约表
CREATE TABLE IF NOT EXISTS t_supplier_fulfillment (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    order_no         VARCHAR(64)  NOT NULL,
    supplier_code    VARCHAR(32)  NOT NULL,
    supplier_name    VARCHAR(128) NOT NULL,
    status           VARCHAR(32)  NOT NULL,
    last_response_at DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 诊断演示数据（幂等）：PO-001 模拟供应商服务不可用
INSERT IGNORE INTO t_supplier_fulfillment (order_no, supplier_code, supplier_name, status, last_response_at) VALUES
    ('PO-001', 'SUP-001', '华东供应商', 'UNAVAILABLE', '2026-11-23 08:00:00'),
    ('PO-002', 'SUP-002', '上海供应商', 'NORMAL', '2026-11-23 08:00:00'),
    ('PO-003', 'SUP-003', '苏州供应商', 'OUT_OF_STOCK', '2026-11-22 17:45:00'),
    ('PO-004', 'SUP-004', '杭州供应商', 'NORMAL', '2026-11-23 08:00:00');

-- 诊断评估数据（幂等）：状态值必须与 agent 的 SupplierStatus 枚举一致
INSERT IGNORE INTO t_supplier_fulfillment (order_no, supplier_code, supplier_name, status, last_response_at) VALUES
    ('PO-101', 'SUP-101', '评估供应商A', 'OUT_OF_STOCK', '2026-12-17 09:00:00'),
    ('PO-102', 'SUP-102', '评估供应商A', 'NORMAL', '2026-12-17 09:00:00'),
    ('PO-103', 'SUP-103', '评估供应商A', 'NORMAL', '2026-12-17 09:00:00'),
    ('PO-104', 'SUP-104', '评估供应商A', 'NORMAL', '2026-12-17 09:00:00'),
    ('PO-105', 'SUP-105', '评估供应商A', 'NORMAL', '2026-12-17 09:00:00'),
    ('PO-106', 'SUP-106', '评估供应商A', 'NORMAL', '2026-12-17 09:00:00'),
    ('PO-108', 'SUP-108', '评估供应商A', 'NORMAL', '2026-12-17 09:00:00'),
    ('PO-109', 'SUP-109', '评估供应商A', 'NORMAL', '2026-12-18 09:00:00');
-- PO-107 故意不插入供应商记录：模拟工具调用失败，触发证据缺口分支
