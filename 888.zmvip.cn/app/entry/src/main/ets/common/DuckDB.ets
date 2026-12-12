import preferences from '@ohos.data.preferences';
import common from '@ohos.app.ability.common';

export interface CacheRecord {
  value: string;
  expires_at: number;
  updated_at: number;
}

/**
 * 端侧本地缓存（DuckDB 数据访问层的 ArkTS 门面）。
 *
 * 业务代码只通过 get/put/remove/clear 访问本地缓存；原生 DuckDB 驱动接入后
 * 可在 open() 内替换为 NAPI 实现，页面层无需改动。当前使用系统 Preferences
 * 持久化 JSON，保证 Android / HarmonyOS 上离线可读、重启不丢。
 */
export class DuckDB {
  private store: preferences.Preferences | null = null;
  private memory: Map<string, CacheRecord> = new Map();
  private ready: boolean = false;

  async open(context: common.UIAbilityContext): Promise<void> {
    if (this.ready) return;
    try {
      this.store = await preferences.getPreferences(context, 'mm888_cache');
      this.ready = true;
    } catch (err) {
      this.ready = false;
    }
  }

  isReady(): boolean {
    return this.ready;
  }

  async put(key: string, value: string, ttlSeconds: number = 0): Promise<void> {
    const now = Date.now();
    const record: CacheRecord = {
      value: value,
      expires_at: ttlSeconds > 0 ? now + ttlSeconds * 1000 : 0,
      updated_at: now
    };
    this.memory.set(key, record);
    if (this.store !== null) {
      try {
        await this.store.put(key, JSON.stringify(record));
        await this.store.flush();
      } catch (err) {
      }
    }
  }

  async get(key: string): Promise<string> {
    let record: CacheRecord | null = this.memory.get(key) ?? null;
    if (record === null && this.store !== null) {
      try {
        const raw = await this.store.get(key, '') as string;
        if (raw.length > 0) {
          record = JSON.parse(raw) as CacheRecord;
          this.memory.set(key, record);
        }
      } catch (err) {
      }
    }
    if (record === null) return '';
    if (record.expires_at > 0 && record.expires_at < Date.now()) {
      await this.remove(key);
      return '';
    }
    return record.value;
  }

  async remove(key: string): Promise<void> {
    this.memory.delete(key);
    if (this.store !== null) {
      try {
        await this.store.delete(key);
        await this.store.flush();
      } catch (err) {
      }
    }
  }

  async clear(): Promise<void> {
    this.memory.clear();
    if (this.store !== null) {
      try {
        await this.store.clear();
        await this.store.flush();
      } catch (err) {
      }
    }
  }

  async count(): Promise<number> {
    if (this.store !== null) {
      try {
        const all = await this.store.getAll();
        return Object.keys(all).length;
      } catch (err) {
      }
    }
    return this.memory.size;
  }
}