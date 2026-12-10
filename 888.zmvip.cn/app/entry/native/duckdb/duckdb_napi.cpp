// 最小 DuckDB NAPI 桥接示例。需要先按 README 放入 DuckDB 头文件/库后再启用编译。
#include <napi/native_api.h>

#include <cstring>
#include <string>
#include <vector>

#include "duckdb.h"

namespace {
duckdb_database g_db = nullptr;
duckdb_connection g_con = nullptr;

std::string jsonEscape(const char *raw) {
  if (raw == nullptr) {
    return "";
  }
  std::string out;
  for (const char *p = raw; *p != '\0'; ++p) {
    switch (*p) {
      case '"': out += "\\\""; break;
      case '\\': out += "\\\\"; break;
      case '\n': out += "\\n"; break;
      case '\r': out += "\\r"; break;
      case '\t': out += "\\t"; break;
      default: out += *p; break;
    }
  }
  return out;
}

std::string getStringArg(napi_env env, napi_value value) {
  size_t len = 0;
  napi_get_value_string_utf8(env, value, nullptr, 0, &len);
  std::vector<char> buf(len + 1, '\0');
  napi_get_value_string_utf8(env, value, buf.data(), buf.size(), &len);
  return std::string(buf.data(), len);
}

napi_value fail(napi_env env, const std::string &message) {
  napi_throw_error(env, nullptr, message.c_str());
  return nullptr;
}

napi_value Ok(napi_env env) {
  napi_value result = nullptr;
  napi_get_boolean(env, true, &result);
  return result;
}

napi_value Open(napi_env env, napi_callback_info info) {
  size_t argc = 1;
  napi_value args[1] = {nullptr};
  napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
  if (argc < 1) {
    return fail(env, "open(path) requires a path");
  }
  if (g_con != nullptr) {
    duckdb_disconnect(&g_con);
  }
  if (g_db != nullptr) {
    duckdb_close(&g_db);
  }
  const std::string path = getStringArg(env, args[0]);
  if (duckdb_open(path.c_str(), &g_db) != DuckDBSuccess) {
    return fail(env, "duckdb_open failed");
  }
  if (duckdb_connect(g_db, &g_con) != DuckDBSuccess) {
    return fail(env, "duckdb_connect failed");
  }
  return Ok(env);
}

napi_value Exec(napi_env env, napi_callback_info info) {
  size_t argc = 1;
  napi_value args[1] = {nullptr};
  napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
  if (argc < 1 || g_con == nullptr) {
    return fail(env, "exec(sql) requires an opened database");
  }
  const std::string sql = getStringArg(env, args[0]);
  duckdb_result result;
  if (duckdb_query(g_con, sql.c_str(), &result) != DuckDBSuccess) {
    const char *err = duckdb_result_error(&result);
    const std::string message = err == nullptr ? "duckdb_query failed" : err;
    duckdb_destroy_result(&result);
    return fail(env, message);
  }
  duckdb_destroy_result(&result);
  return Ok(env);
}

napi_value Query(napi_env env, napi_callback_info info) {
  size_t argc = 1;
  napi_value args[1] = {nullptr};
  napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
  if (argc < 1 || g_con == nullptr) {
    return fail(env, "query(sql) requires an opened database");
  }
  const std::string sql = getStringArg(env, args[0]);
  duckdb_result result;
  if (duckdb_query(g_con, sql.c_str(), &result) != DuckDBSuccess) {
    const char *err = duckdb_result_error(&result);
    const std::string message = err == nullptr ? "duckdb_query failed" : err;
    duckdb_destroy_result(&result);
    return fail(env, message);
  }

  const idx_t columns = duckdb_column_count(&result);
  const idx_t rows = duckdb_row_count(&result);
  std::string json = "[";
  for (idx_t row = 0; row < rows; ++row) {
    if (row > 0) {
      json += ",";
    }
    json += "{";
    for (idx_t col = 0; col < columns; ++col) {
      if (col > 0) {
        json += ",";
      }
      const char *name = duckdb_column_name(&result, col);
      char *value = duckdb_value_varchar(&result, col, row);
      json += "\"";
      json += jsonEscape(name);
      json += "\":\"";
      json += jsonEscape(value);
      json += "\"";
      duckdb_free(value);
    }
    json += "}";
  }
  json += "]";
  duckdb_destroy_result(&result);

  napi_value out = nullptr;
  napi_create_string_utf8(env, json.c_str(), json.size(), &out);
  return out;
}

napi_value Close(napi_env env, napi_callback_info info) {
  if (g_con != nullptr) {
    duckdb_disconnect(&g_con);
  }
  if (g_db != nullptr) {
    duckdb_close(&g_db);
  }
  return Ok(env);
}

napi_value Init(napi_env env, napi_value exports) {
  napi_property_descriptor desc[] = {
    {"open", nullptr, Open, nullptr, nullptr, nullptr, napi_default, nullptr},
    {"exec", nullptr, Exec, nullptr, nullptr, nullptr, napi_default, nullptr},
    {"query", nullptr, Query, nullptr, nullptr, nullptr, napi_default, nullptr},
    {"close", nullptr, Close, nullptr, nullptr, nullptr, napi_default, nullptr},
  };
  napi_define_properties(env, exports, sizeof(desc) / sizeof(desc[0]), desc);
  return exports;
}

napi_module duckdbModule = {
  1,
  0,
  nullptr,
  "duckdb_napi",
  Init,
  nullptr,
  {0},
};
}  // namespace

extern "C" __attribute__((constructor)) void RegisterDuckDBModule() {
  napi_module_register(&duckdbModule);
}
