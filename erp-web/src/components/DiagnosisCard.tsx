import type { DiagnosisResult } from '../types';

const ROOT_CAUSE_LABELS: Record<string, string> = {
  SUPPLIER_OUT_OF_STOCK: '供应商缺货',
  ORDER_NOT_SHIPPED: '订单未发货',
  LOGISTICS_DELAYED: '物流延迟',
  WAREHOUSE_PENDING_INBOUND: '待入库',
  WAREHOUSE_INBOUND_REJECTED: '入库被拒',
  NO_ANOMALY: '正常签收',
  DATA_CONTRADICTION: '数据矛盾',
  EVIDENCE_GAP: '证据缺口',
  UNDETERMINED: '无法判定',
};

const CONTROL_META: Record<string, { label: string; tone: string }> = {
  AUTO: { label: '可自动处理', tone: 'ok' },
  HUMAN: { label: '转人工', tone: 'warn' },
  BLOCK: { label: '阻断处置', tone: 'danger' },
};

export function DiagnosisCard({ result }: { result: DiagnosisResult }) {
  const control = CONTROL_META[result.controlSuggestion] ?? {
    label: result.controlSuggestion,
    tone: 'warn',
  };
  const totalMs = result.nodeMetrics.reduce((sum, item) => sum + item.durationMs, 0);
  const totalTokens = result.nodeMetrics.reduce((sum, item) => sum + item.tokensEstimated, 0);
  const totalCalls = result.nodeMetrics.reduce((sum, item) => sum + item.toolCalls, 0);
  const okCount = result.evidence.filter((item) => item.success).length;

  return (
    <div className="card">
      <div className="card-head">
        <span className={`badge badge-${control.tone}`}>{control.label}</span>
        <span className="card-title">{ROOT_CAUSE_LABELS[result.rootCause] ?? '未知根因'}</span>
        <span className="card-code">{result.rootCause}</span>
      </div>

      <p className="card-action">{result.suggestedAction}</p>
      {result.requiresConfirmation && <p className="hint">执行前需人工确认，本助手不会直接操作业务数据。</p>}

      {result.reliedOn.length > 0 && (
        <div className="chips">
          <span className="chips-label">依赖证据</span>
          {result.reliedOn.map((tool) => (
            <code key={tool} className="chip">
              {tool}
            </code>
          ))}
        </div>
      )}

      <details className="fold" open={okCount < result.evidence.length}>
        <summary>
          证据链 <span className="muted">{okCount}/{result.evidence.length} 成功</span>
        </summary>
        <ul className="evidence">
          {result.evidence.map((item, index) => (
            <li key={`${item.tool}-${index}`} className={item.success ? 'ev-ok' : 'ev-fail'}>
              <span className="ev-dot" />
              <code className="ev-tool">{item.tool}</code>
              <span className="ev-summary">{item.summary}</span>
            </li>
          ))}
        </ul>
      </details>

      <details className="fold">
        <summary>
          节点指标 <span className="muted">{totalMs}ms · ≈{totalTokens} tokens · {totalCalls} 次工具调用</span>
        </summary>
        <table className="metrics">
          <thead>
            <tr>
              <th>节点</th>
              <th>耗时</th>
              <th>token 估算</th>
              <th>工具调用</th>
            </tr>
          </thead>
          <tbody>
            {result.nodeMetrics.map((metric) => (
              <tr key={metric.node}>
                <td>{metric.node}</td>
                <td>{metric.durationMs}ms</td>
                <td>{metric.tokensEstimated}</td>
                <td>{metric.toolCalls}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </div>
  );
}
