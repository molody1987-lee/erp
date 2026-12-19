import type { DiagnosisResult } from './types';

const ORDER_NO_PATTERN = /\b(PO-\d{3,})\b/i;

export function extractOrderNo(text: string): string | null {
  const matched = ORDER_NO_PATTERN.exec(text);
  return matched ? matched[1].toUpperCase() : null;
}

export async function diagnose(orderNo: string, question: string): Promise<DiagnosisResult> {
  const response = await fetch('/agent/delivery-diagnoses', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ orderNo, operatorId: 1, question }),
  });

  let body: { code?: number; message?: string; data?: DiagnosisResult } | null = null;
  try {
    body = await response.json();
  } catch {
    throw new Error(`服务返回非 JSON 内容（HTTP ${response.status}）`);
  }

  if (!response.ok) {
    throw new Error(body?.message ?? `请求失败（HTTP ${response.status}）`);
  }
  if (!body?.data) {
    throw new Error(body?.message ?? '诊断结果为空');
  }
  return body.data;
}
