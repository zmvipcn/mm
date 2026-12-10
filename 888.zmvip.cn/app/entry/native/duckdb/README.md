# DuckDB 原生桥接

ArkTS 不能直接链接 DuckDB，需要使用 NAPI 把 DuckDB C API 暴露给 ArkTS。

## 目录

- `duckdb_napi.cpp`：最小 NAPI 桥接（open / exec / query）
- `CMakeLists.txt`：编译为 `libduckdb_napi.so`
- `db/duckdb/001_local.sql`：端侧建表 SQL

## 接入步骤

1. 下载 DuckDB amalgamation 或官方源码，放入 `entry/native/duckdb/third_party/`。
2. 在 `entry/build-profile.json5` 增加原生构建配置：

```json5
"buildOption": {
  "externalNativeOptions": {
    "path": "./native/duckdb/CMakeLists.txt",
    "arguments": "-DDUCKDB_ROOT=${projectDir}/native/duckdb",
    "cppFlags": ""
  }
}
```

3. 在 ArkTS 中新增 `NativeDuckDBDriver`，通过 `import duckdb from 'libduckdb_napi.so'` 调用：
   - `open(path)`
   - `exec(sql)`
   - `query(sql)` 返回 JSON 字符串
4. 用 `new DuckDB(new NativeDuckDBDriver(path))` 替换当前的 `new DuckDB()`。
5. 首次启动执行 `db/duckdb/001_local.sql`。

> 当前仓库未包含 DuckDB 二进制/源码，默认使用 `MemoryDuckDBDriver` 以便在 DevEco Studio 中预览 UI。
> Android、HarmonyOS、iOS 三端需要分别产出/链接对应的 DuckDB 原生库。
