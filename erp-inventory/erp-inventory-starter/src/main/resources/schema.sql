-- ERP Inventory 采购入库数据库表结构
-- 按 001-stock-inbound/design.md 第 6 节定义

CREATE TABLE IF NOT EXISTS t_stock_inbound (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    order_no      VARCHAR(32)   NOT NULL,
    source_order_no VARCHAR(64) NULL,
    supplier_id   BIGINT        NOT NULL,
    supplier_name VARCHAR(128)  NOT NULL,
    warehouse_id  BIGINT        NOT NULL,
    status        VARCHAR(20)   NOT NULL,
    total_amount  DECIMAL(18,2) NOT NULL,
    confirmed_by  BIGINT        NULL,
    confirmed_at  DATETIME      NULL,
    cancelled_by  BIGINT        NULL,
    cancelled_at  DATETIME      NULL,
    version       INT           NOT NULL DEFAULT 0,
    deleted       TINYINT       NOT NULL DEFAULT 0,
    created_at    DATETIME      NOT NULL,
    updated_at    DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_source_order_no (source_order_no),
    KEY idx_warehouse_status_created (warehouse_id, status, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 到货诊断演示数据（幂等）：PO-002 已有入库单但仍在作业中
INSERT IGNORE INTO t_stock_inbound
    (order_no, source_order_no, supplier_id, supplier_name, warehouse_id, status,
     total_amount, version, deleted, created_at, updated_at)
VALUES
    ('SI20261123000001', 'PO-002', 2, '上海供应商', 1, 'DRAFT',
     0.00, 0, 0, '2026-11-23 08:20:00', '2026-11-23 08:20:00');

CREATE TABLE IF NOT EXISTS t_stock_inbound_item (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    inbound_id    BIGINT        NOT NULL,
    product_id    BIGINT        NOT NULL,
    product_name  VARCHAR(128)  NOT NULL,
    quantity      DECIMAL(18,4) NOT NULL,
    unit_price    DECIMAL(18,2) NOT NULL,
    amount        DECIMAL(18,2) NOT NULL,
    deleted       TINYINT       NOT NULL DEFAULT 0,
    created_at    DATETIME      NOT NULL,
    updated_at    DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_inbound_id (inbound_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 库存余额（三态模型：quantity 实库存、locked 已锁定、available = quantity - locked 可用）
CREATE TABLE IF NOT EXISTS t_stock_balance (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    warehouse_id BIGINT        NOT NULL,
    product_id   BIGINT        NOT NULL,
    quantity     DECIMAL(18,4) NOT NULL DEFAULT 0,
    locked       DECIMAL(18,4) NOT NULL DEFAULT 0,
    version      INT           NOT NULL DEFAULT 0,
    deleted      TINYINT       NOT NULL DEFAULT 0,
    created_at   DATETIME      NOT NULL,
    updated_at   DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warehouse_product (warehouse_id, product_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 002-stock-transfer 使用的表（调拨单）
CREATE TABLE IF NOT EXISTS t_stock_transfer (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    transfer_no         VARCHAR(32)   NOT NULL,
    source_warehouse_id BIGINT        NOT NULL,
    target_warehouse_id BIGINT        NOT NULL,
    status              VARCHAR(20)   NOT NULL,
    total_quantity      DECIMAL(18,4) NOT NULL,
    confirmed_by        BIGINT        NULL,
    confirmed_at        DATETIME      NULL,
    cancelled_by        BIGINT        NULL,
    cancelled_at        DATETIME      NULL,
    version             INT           NOT NULL DEFAULT 0,
    deleted             TINYINT       NOT NULL DEFAULT 0,
    created_at          DATETIME      NOT NULL,
    updated_at          DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_transfer_no (transfer_no),
    KEY idx_source_status_created (source_warehouse_id, status, created_at),
    KEY idx_target_created (target_warehouse_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS t_stock_transfer_item (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    transfer_id  BIGINT        NOT NULL,
    product_id   BIGINT        NOT NULL,
    product_name VARCHAR(128)  NOT NULL,
    quantity     DECIMAL(18,4) NOT NULL,
    deleted      TINYINT       NOT NULL DEFAULT 0,
    created_at   DATETIME      NOT NULL,
    updated_at   DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_transfer_id (transfer_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 单据锁定记录（每次 reserve 生成一条，释放/确认/取消都从此表查依据）
-- 状态：OCCUPIED 已锁定 | CONFIRMED 已从锁定转为实扣 | CANCELLED 已释放回可用
CREATE TABLE IF NOT EXISTS t_stock_reservation (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    reservation_no   VARCHAR(32)   NOT NULL,
    source_type      VARCHAR(20)   NOT NULL,
    source_id        BIGINT        NOT NULL,
    source_no        VARCHAR(32)   NOT NULL,
    warehouse_id     BIGINT        NOT NULL,
    total_quantity   DECIMAL(18,4) NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    expire_at        DATETIME      NULL,
    lock_by          BIGINT        NOT NULL,
    lock_at          DATETIME      NOT NULL,
    cancel_by        BIGINT        NULL,
    cancel_at        DATETIME      NULL,
    cancel_reason    VARCHAR(64)   NULL,
    confirm_by       BIGINT        NULL,
    confirm_at       DATETIME      NULL,
    version          INT           NOT NULL DEFAULT 0,
    deleted          TINYINT       NOT NULL DEFAULT 0,
    created_at       DATETIME      NOT NULL,
    updated_at       DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_reservation_no (reservation_no),
    KEY idx_source (source_type, source_id),
    KEY idx_warehouse_status_expire (warehouse_id, status, expire_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS t_stock_reservation_item (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    reservation_id  BIGINT        NOT NULL,
    product_id      BIGINT        NOT NULL,
    product_name    VARCHAR(128)  NOT NULL,
    quantity        DECIMAL(18,4) NOT NULL,
    version         INT           NOT NULL DEFAULT 0,
    deleted         TINYINT       NOT NULL DEFAULT 0,
    created_at      DATETIME      NOT NULL,
    updated_at      DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_reservation_id (reservation_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 库存流水表（append-only，记录每一次库存变动的 before/after）
-- 审计追溯 + 数据对账 + 问题排查
CREATE TABLE IF NOT EXISTS t_stock_flow (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    flow_no        VARCHAR(32)   NOT NULL,
    warehouse_id   BIGINT        NOT NULL,
    product_id     BIGINT        NOT NULL,
    change_type    VARCHAR(32)   NOT NULL,
    source_type    VARCHAR(20)   NOT NULL,
    source_id      BIGINT        NOT NULL,
    source_no      VARCHAR(32)   NULL,
    before_qty     DECIMAL(18,4) NOT NULL,
    before_locked  DECIMAL(18,4) NOT NULL,
    change_qty     DECIMAL(18,4) NOT NULL,
    change_locked  DECIMAL(18,4) NOT NULL,
    after_qty      DECIMAL(18,4) NOT NULL,
    after_locked   DECIMAL(18,4) NOT NULL,
    operator_id    BIGINT        NOT NULL,
    remark         VARCHAR(256)  NULL,
    deleted        TINYINT       NOT NULL DEFAULT 0,
    created_at     DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_flow_no (flow_no),
    KEY idx_warehouse_product_created (warehouse_id, product_id, created_at),
    KEY idx_source (source_type, source_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 诊断评估数据（幂等）：入库单状态映射 PENDING_INBOUND / INBOUND / REJECTED
INSERT IGNORE INTO t_stock_inbound
    (order_no, source_order_no, supplier_id, supplier_name, warehouse_id, status,
     total_amount, confirmed_by, confirmed_at, cancelled_by, cancelled_at,
     version, deleted, created_at, updated_at)
VALUES
    ('SI20261217000104', 'PO-104', 104, '评估供应商A', 1, 'DRAFT',
     0.00, NULL, NULL, NULL, NULL, 0, 0, '2026-12-17 09:00:00', '2026-12-17 09:00:00'),
    ('SI20261217000105', 'PO-105', 105, '评估供应商A', 1, 'CANCELLED',
     0.00, NULL, NULL, 105, '2026-12-17 09:10:00', 0, 0, '2026-12-17 09:00:00', '2026-12-17 09:10:00'),
    ('SI20261217000106', 'PO-106', 106, '评估供应商A', 1, 'DRAFT',
     0.00, NULL, NULL, NULL, NULL, 0, 0, '2026-12-17 09:00:00', '2026-12-17 09:00:00'),
    ('SI20261217000108', 'PO-108', 108, '评估供应商A', 1, 'CONFIRMED',
     0.00, 108, '2026-12-17 09:20:00', NULL, NULL, 0, 0, '2026-12-17 09:00:00', '2026-12-17 09:20:00'),
    ('SI20261218000109', 'PO-109', 109, '评估供应商A', 1, 'CONFIRMED',
     0.00, 109, '2026-12-18 09:20:00', NULL, NULL, 0, 0, '2026-12-18 09:00:00', '2026-12-18 09:20:00');
