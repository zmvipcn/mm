export interface ApiEnvelope<T> {
  code: number;
  message: string;
  data: T;
}

export interface HealthData {
  status: string;
  service?: string;
  version?: string;
  time?: string;
}

export interface SiteConfig {
  name: string;
  domain: string;
  description: string;
  version: string;
  stack: string[];
}

export class LocalMessage {
  id: string;
  conversationId: string;
  senderUid: number;
  type: string;
  content: string;
  createdAt: number;
  pending: boolean;

  constructor(
    id: string,
    conversationId: string,
    senderUid: number,
    type: string,
    content: string,
    createdAt: number,
    pending: boolean
  ) {
    this.id = id;
    this.conversationId = conversationId;
    this.senderUid = senderUid;
    this.type = type;
    this.content = content;
    this.createdAt = createdAt;
    this.pending = pending;
  }
}
