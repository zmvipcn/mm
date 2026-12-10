import { LocalMessage } from './Models';

/**
 * 端侧数据访问协议。
 *
 * 生产实现使用 DuckDB 原生库（见 entry/native/duckdb）：
 * - 建表 SQL：db/duckdb/001_local.sql
 * - 原生驱动通过 NAPI 暴露 open/exec/query
 * - 本文件默认使用 MemoryDriver，保证在未接入原生库时仍可预览 UI
 */
export interface LocalDBDriver {
  open(): Promise<void>;
  close(): Promise<void>;
  insertMessage(message: LocalMessage): Promise<void>;
  recentMessages(limit: number): Promise<LocalMessage[]>;
  setSyncState(key: string, value: string): Promise<void>;
  getSyncState(key: string): Promise<string>;
}

export class MemoryDuckDBDriver implements LocalDBDriver {
  private messages: LocalMessage[] = [];
  private sync: Map<string, string> = new Map<string, string>();

  async open(): Promise<void> {
    return;
  }

  async close(): Promise<void> {
    this.messages = [];
    this.sync.clear();
  }

  async insertMessage(message: LocalMessage): Promise<void> {
    this.messages.push(message);
  }

  async recentMessages(limit: number): Promise<LocalMessage[]> {
    const sorted = this.messages.slice().sort((a: LocalMessage, b: LocalMessage) => b.createdAt - a.createdAt);
    return sorted.slice(0, limit);
  }

  async setSyncState(key: string, value: string): Promise<void> {
    this.sync.set(key, value);
  }

  async getSyncState(key: string): Promise<string> {
    const value = this.sync.get(key);
    return value === undefined ? '' : value;
  }
}

export class DuckDB implements LocalDBDriver {
  private driver: LocalDBDriver;

  constructor(driver: LocalDBDriver = new MemoryDuckDBDriver()) {
    this.driver = driver;
  }

  open(): Promise<void> {
    return this.driver.open();
  }

  close(): Promise<void> {
    return this.driver.close();
  }

  insertMessage(message: LocalMessage): Promise<void> {
    return this.driver.insertMessage(message);
  }

  recentMessages(limit: number = 50): Promise<LocalMessage[]> {
    return this.driver.recentMessages(limit);
  }

  setSyncState(key: string, value: string): Promise<void> {
    return this.driver.setSyncState(key, value);
  }

  getSyncState(key: string): Promise<string> {
    return this.driver.getSyncState(key);
  }
}
