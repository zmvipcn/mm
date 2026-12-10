cmake_minimum_required(VERSION 3.5.0)
project(duckdb_napi)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(NOT DEFINED DUCKDB_ROOT)
  set(DUCKDB_ROOT ${CMAKE_CURRENT_SOURCE_DIR})
endif()

add_library(duckdb_napi SHARED duckdb_napi.cpp)

target_include_directories(duckdb_napi PRIVATE
  ${DUCKDB_ROOT}
  ${DUCKDB_ROOT}/third_party
)

# 二选一：
# 1) 使用 DuckDB amalgamation：把 duckdb.cpp 一起编译
# target_sources(duckdb_napi PRIVATE ${DUCKDB_ROOT}/third_party/duckdb.cpp)
# 2) 使用预编译动态库：设置 DUCKDB_LIB 指向 libduckdb.so
if(DEFINED DUCKDB_LIB)
  target_link_libraries(duckdb_napi PUBLIC ${DUCKDB_LIB})
endif()
