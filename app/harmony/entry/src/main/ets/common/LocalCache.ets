import relationalStore from '@ohos.data.relationalStore';
import common from '@ohos.app.ability.common';

const MAX_MESSAGES = 200;

export class LocalCache {
  private store: relationalStore.RdbStore | null = null;
  private readyPromise: Promise<void>;

  constructor(context: common.Context) {
    this.readyPromise = this.init(context);
  }

  async ready(): Promise<void> {
    await this.readyPromise;
  }

  private async init(context: common.Context): Promise<void> {
    try {
      this.store = await relationalStore.getRdbStore(context, {
        name: 'mm_cache.db',
        securityLevel: relationalStore.SecurityLevel.S1
      });
      await this.store.executeSql(
        'CREATE TABLE IF NOT EXISTS cache_entries (' +
          'uid INTEGER NOT NULL, kind TEXT NOT NULL, conversation_id INTEGER NOT NULL DEFAULT 0, ' +
          'position INTEGER NOT NULL, payload TEXT NOT NULL, ' +
          'PRIMARY KEY (uid, kind, conversation_id, position))'
      );
    } catch (e) {
      this.store = null;
    }
  }

  async load<T>(uid: number, kind: string, conversationId: number = 0): Promise<T[]> {
    await this.readyPromise;
    const store = this.store;
    if (store === null) {
      return [];
    }
    const result: T[] = [];
    const rs = await store.querySql(
      'SELECT payload FROM cache_entries WHERE uid = ? AND kind = ? AND conversation_id = ? ORDER BY position',
      [uid, kind, conversationId]
    );
    try {
      if (rs.goToFirstRow()) {
        do {
          try {
            result.push(JSON.parse(rs.getString(0)) as T);
          } catch (e) {
            // skip invalid row
          }
        } while (rs.goToNextRow());
      }
    } finally {
      rs.close();
    }
    return result;
  }

  async save<T>(uid: number, kind: string, list: T[], conversationId: number = 0): Promise<void> {
    await this.readyPromise;
    const store = this.store;
    if (store === null) {
      return;
    }
    await store.executeSql(
      'DELETE FROM cache_entries WHERE uid = ? AND kind = ? AND conversation_id = ?',
      [uid, kind, conversationId]
    );
    for (let i = 0; i < list.length; i++) {
      await store.executeSql(
        'INSERT INTO cache_entries (uid, kind, conversation_id, position, payload) VALUES (?, ?, ?, ?, ?)',
        [uid, kind, conversationId, i, JSON.stringify(list[i])]
      );
    }
  }

  async saveMessages<T>(uid: number, conversationId: number, list: T[]): Promise<void> {
    const keep = list.length > MAX_MESSAGES ? list.slice(list.length - MAX_MESSAGES) : list;
    await this.save(uid, 'messages', keep, conversationId);
  }

  async sizeBytes(uid: number): Promise<number> {
    await this.readyPromise;
    const store = this.store;
    if (store === null) {
      return 0;
    }
    const rs = await store.querySql(
      'SELECT COALESCE(SUM(LENGTH(payload)), 0) FROM cache_entries WHERE uid = ?',
      [uid]
    );
    try {
      return rs.goToFirstRow() ? rs.getLong(0) : 0;
    } finally {
      rs.close();
    }
  }

  async clear(uid: number): Promise<void> {
    await this.readyPromise;
    const store = this.store;
    if (store === null) {
      return;
    }
    await store.executeSql('DELETE FROM cache_entries WHERE uid = ?', [uid]);
  }
}
