-- ERP Logistics 物流轨迹表
CREATE TABLE IF NOT EXISTS t_shipment (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    order_no    VARCHAR(64)  NOT NULL,
    tracking_no VARCHAR(64)  NOT NULL,
    status      VARCHAR(32)  NOT NULL,
    last_node   VARCHAR(128) NOT NULL,
    updated_at  DATETIME     NOT NULL,
    created_at  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 诊断演示数据（幂等）
INSERT IGNORE INTO t_shipment (order_no, tracking_no, status, last_node, updated_at, created_at) VALUES
    ('PO-001', 'SF1000000001', 'IN_TRANSIT', '苏州中转场', '2026-11-23 07:20:00', '2026-11-22 10:00:00'),
    ('PO-002', 'SF1000000002', 'ARRIVED_AT_WAREHOUSE', '上海仓', '2026-11-23 08:10:00', '2026-11-21 10:00:00'),
    ('PO-003', 'SF1000000003', 'NOT_SHIPPED', '供应商仓库', '2026-11-22 18:00:00', '2026-11-22 18:00:00'),
    ('PO-004', 'SF1000000004', 'DELAYED', '杭州分拨中心', '2026-11-23 06:30:00', '2026-11-20 10:00:00');
