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
