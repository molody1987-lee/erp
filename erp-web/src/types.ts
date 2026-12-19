export interface EvidenceItem {
  tool: string;
  success: boolean;
  summary: string;
}

export interface NodeMetric {
  node: string;
  durationMs: number;
  tokensEstimated: number;
  toolCalls: number;
}

export interface DiagnosisResult {
  orderNo: string;
  rootCause: string;
  conclusion: string;
  controlSuggestion: string;
  suggestedAction: string;
  requiresConfirmation: boolean;
  reliedOn: string[];
  evidence: EvidenceItem[];
  nodeMetrics: NodeMetric[];
}

export interface ChatMessage {
  id: string;
  role: 'user' | 'assistant';
  text: string;
  result?: DiagnosisResult;
  error?: string;
  animate?: boolean;
}

export interface Conversation {
  id: string;
  title: string;
  createdAt: number;
  updatedAt: number;
  messages: ChatMessage[];
}
