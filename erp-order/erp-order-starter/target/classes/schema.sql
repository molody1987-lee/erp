-- ERP Sales Order 销售订单数据库表结构

CREATE TABLE IF NOT EXISTS t_sales_order (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    order_no        VARCHAR(32)   NOT NULL,
    customer_id     BIGINT        NULL,
    customer_name   VARCHAR(128)  NOT NULL,
    warehouse_id     BIGINT        NOT NULL,
    reservation_no   VARCHAR(32)   NULL,
    status           VARCHAR(20)   NOT NULL,
    total_amount    DECIMAL(18,2) NOT NULL,
    submit_by       BIGINT        NULL,
    submit_at       DATETIME      NULL,
    pay_by          BIGINT        NULL,
    pay_at          DATETIME      NULL,
    ship_by         BIGINT        NULL,
    ship_at         DATETIME      NULL,
    sign_by         BIGINT        NULL,
    sign_at         DATETIME      NULL,
    cancel_by       BIGINT        NULL,
    cancel_at       DATETIME      NULL,
    version         INT           NOT NULL DEFAULT 0,
    deleted         TINYINT       NOT NULL DEFAULT 0,
    created_at      DATETIME      NOT NULL,
    updated_at      DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_status_customer_created (status, customer_name, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS t_sales_order_item (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    order_id       BIGINT        NOT NULL,
    product_id     BIGINT        NOT NULL,
    product_name   VARCHAR(128)  NOT NULL,
    quantity       DECIMAL(18,4) NOT NULL,
    unit_price     DECIMAL(18,2) NOT NULL,
    amount         DECIMAL(18,2) NOT NULL,
    deleted        TINYINT       NOT NULL DEFAULT 0,
    created_at     DATETIME      NOT NULL,
    updated_at     DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_order_id (order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
