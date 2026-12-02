/**
 * 销售订单 API —— TypeScript 请求/响应类型定义
 *
 * 依据：
 *   - specs/001-sales-order/design.md §7 接口契约
 *   - openspec/changes/optimize-order-state-machine/specs/sales-order/spec.md（场景）
 *   - 后端接口层 records（erp-order-interfaces）：字段名与可选性以 @NotNull/@NotBlank 校验注解为准
 *
 * 约定：
 *   - 请求字段：必填（后端有 @NotNull/@NotBlank）→ 非可选；无校验注解 → 可选（如 customerId）
 *   - 响应字段：可能为 null（JSON 序列化为 null）→ `T | null`；不会为 null → 非可选
 *   - 金额/数量后端为 BigDecimal，JSON 序列化为 number
 *   - 时间后端为 LocalDateTime/LocalDate，JSON 序列化为 ISO-8601 字符串（yyyy-MM-ddTHH:mm:ss / yyyy-MM-dd）
 */

// ========== 状态 ==========

/** 销售订单状态（SalesOrderStatus 枚举六值，与后端严格一致） */
export type SalesOrderStatus =
  | 'CREATED'
  | 'PENDING_PAYMENT'
  | 'PAID'
  | 'SHIPPED'
  | 'SIGNED'
  | 'CANCELLED';

export const SALES_ORDER_STATUSES: readonly SalesOrderStatus[] = [
  'CREATED',
  'PENDING_PAYMENT',
  'PAID',
  'SHIPPED',
  'SIGNED',
  'CANCELLED',
] as const;

// ========== 通用包装 ==========

/** 统一响应体 ApiResponse<T>（成功时 code=0） */
export interface ApiResponse<T> {
  code: number;
  message: string;
  /** Void 端点（如 submit/pay/ship/sign/cancel/modify）成功时为 null */
  data: T | null;
}

/** 错误响应体 GlobalExceptionHandler.ErrorResponse（非 2xx 时返回，无 ApiResponse 包装） */
export interface ErrorResponse {
  code: number;
  message: string;
}

/** 错误码（GlobalExceptionHandler 映射） */
export type ErrorCode =
  | 40001 // 明细为空/数量非法
  | 40002 // IllegalArgumentException
  | 40003 // @Valid 参数校验失败
  | 40401 // 订单不存在
  | 40901 // 状态不允许流转
  | 40902 // 其他领域异常（含乐观锁冲突）
  | 50201; // 库存预留失败

/** 分页结果 PageResult<T> */
export interface PageResult<T> {
  records: T[];
  total: number;
  current: number;
  size: number;
}

// ========== 请求 ==========

/** 销售订单明细请求（创建/修改共用） */
export interface SalesOrderItemRequest {
  productId: number; // @NotNull
  productName: string; // @NotBlank
  quantity: number; // @NotNull，必须 > 0
  unitPrice: number; // @NotNull，必须 ≥ 0
}

/**
 * 创建销售订单请求
 * POST /api/sales-orders → 201
 * 无校验注解：customerId 可选（后端允许为空）
 */
export interface CreateSalesOrderRequest {
  customerId?: number | null;
  customerName: string; // @NotBlank
  warehouseId: number; // @NotNull
  items: SalesOrderItemRequest[]; // @NotEmpty，至少 1 条
}

/**
 * 修改销售订单请求（仅 CREATED 状态可修改）
 * PUT /api/sales-orders/{id} → 200；非 CREATED → 409
 */
export interface ModifySalesOrderRequest {
  customerId?: number | null;
  customerName: string; // @NotBlank
  warehouseId: number; // @NotNull
  items: SalesOrderItemRequest[]; // @NotEmpty，至少 1 条
}

/** 提交订单进入待支付：POST /api/sales-orders/{id}/submit → 200 */
export interface SubmitSalesOrderRequest {
  operatorId: number; // @NotNull
}

/** 标记已支付（触发库存预留）：POST /api/sales-orders/{id}/pay → 200；非待支付 409；预留失败 502(50201) */
export interface PaySalesOrderRequest {
  operatorId: number; // @NotNull
}

/** 发货：POST /api/sales-orders/{id}/ship → 200；非已支付 409 */
export interface ShipSalesOrderRequest {
  operatorId: number; // @NotNull
}

/** 签收：POST /api/sales-orders/{id}/sign → 200；非已发货 409 */
export interface SignSalesOrderRequest {
  operatorId: number; // @NotNull
}

/** 取消：POST /api/sales-orders/{id}/cancel → 200；已发货/已签收/重复取消 409 */
export interface CancelSalesOrderRequest {
  operatorId: number; // @NotNull
}

/** 分页列表查询参数：GET /api/sales-orders?status=&customerName=&fromDate=&toDate=&page=&size= */
export interface SalesOrderPageQuery {
  status?: SalesOrderStatus;
  customerName?: string;
  fromDate?: string; // yyyy-MM-dd
  toDate?: string; // yyyy-MM-dd
  page?: number; // 默认 1
  size?: number; // 默认 20
}

// ========== 响应 ==========

/** 创建订单响应：POST /api/sales-orders → 201 的 data */
export interface CreateSalesOrderResponse {
  id: number;
  orderNo: string; // SO{yyyyMMdd}{6位序号}
}

/** 销售订单明细响应（详情 items 元素） */
export interface SalesOrderItemResponse {
  productId: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  amount: number; // quantity × unitPrice
}

/**
 * 销售订单详情响应：GET /api/sales-orders/{id} → 200 的 data
 * 流转审计字段在对应流转发生前为 null
 */
export interface SalesOrderResponse {
  id: number;
  orderNo: string;
  customerName: string;
  warehouseId: number;
  status: SalesOrderStatus;
  totalAmount: number;
  items: SalesOrderItemResponse[];
  submitBy: number | null;
  submitAt: string | null;
  payBy: number | null;
  payAt: string | null;
  shipBy: number | null;
  shipAt: string | null;
  signBy: number | null;
  signAt: string | null;
  cancelBy: number | null;
  cancelAt: string | null;
  createdAt: string;
  updatedAt: string;
}

/** 分页列表元素：GET /api/sales-orders → 200 的 data.records 元素 */
export interface SalesOrderListItemResponse {
  id: number;
  orderNo: string;
  customerName: string;
  warehouseId: number;
  status: SalesOrderStatus;
  totalAmount: number;
  createdAt: string;
  updatedAt: string;
}

/** 分页列表响应 data */
export type SalesOrderPageResponse = PageResult<SalesOrderListItemResponse>;

// ========== 端点汇总（含各状态码，与 spec 场景一致） ==========

export const SALES_ORDER_API = {
  create: { method: 'POST', path: '/api/sales-orders', success: 201 },
  modify: { method: 'PUT', path: '/api/sales-orders/{id}', success: 200 },
  submit: { method: 'POST', path: '/api/sales-orders/{id}/submit', success: 200 },
  pay: { method: 'POST', path: '/api/sales-orders/{id}/pay', success: 200 },
  ship: { method: 'POST', path: '/api/sales-orders/{id}/ship', success: 200 },
  sign: { method: 'POST', path: '/api/sales-orders/{id}/sign', success: 200 },
  cancel: { method: 'POST', path: '/api/sales-orders/{id}/cancel', success: 200 },
  delete: { method: 'DELETE', path: '/api/sales-orders/{id}', success: 204 },
  detail: { method: 'GET', path: '/api/sales-orders/{id}', success: 200 },
  page: { method: 'GET', path: '/api/sales-orders', success: 200 },
} as const;
