#!/usr/bin/env python3
"""One-shot migration from legacy 888 MySQL to the new PostgreSQL database.

Reads the legacy ThinkPHP .env for MySQL credentials and the new server .env
for DATABASE_URL. Chat/friend tables and operation logs are intentionally
skipped. The legacy database is opened read-only and never modified.
"""
import argparse
import os
import re
import subprocess
import sys

TABLES = [
    ("daily_assets", ["id", "uid", "asset_date", "total_asset", "cash", "stock_value", "daily_profit", "daily_rate", "weekly_profit", "monthly_profit", "net_value", "created_at", "updated_at"],
     "SELECT id,user_id,asset_date,total_asset,cash,stock_value,daily_profit,daily_rate,weekly_profit,monthly_profit,net_value,created_at,updated_at FROM daily_assets"),
    ("net_values", ["id", "uid", "value_date", "net_value", "total_asset", "total_shares", "transfer_in", "transfer_out", "daily_change", "created_at", "updated_at"],
     "SELECT id,user_id,value_date,net_value,total_asset,total_shares,transfer_in,transfer_out,daily_change,created_at,updated_at FROM net_values"),
    ("transfers", ["id", "from_uid", "to_uid", "amount", "transfer_type", "transfer_date", "price_per_share", "shares", "remaining_shares", "notes", "product_id", "product_name", "product_type", "confirmed", "confirmed_by_from", "confirmed_by_to", "created_at", "updated_at", "confirmed_at", "delete_requested", "delete_requested_at", "delete_requester_id"],
     "SELECT id,from_user_id,to_user_id,amount,transfer_type,transfer_date,price_per_share,shares,remaining_shares,notes,product_id,product_name,product_type,confirmed,confirmed_by_from,confirmed_by_to,created_at,updated_at,confirmed_at,delete_requested,delete_requested_at,delete_requester_id FROM transfers"),
    ("stocks", ["id", "stock_code", "stock_name", "current_price", "prev_close", "open_price", "high_price", "low_price", "change_percent", "change_amount", "volume", "amount", "last_update"],
     "SELECT id,stock_code,stock_name,current_price,prev_close,open_price,high_price,low_price,change_percent,change_amount,volume,amount,last_update FROM stocks"),
    ("user_stocks", ["id", "uid", "stock_code", "stock_name", "total_shares", "avg_cost", "total_cost", "is_watchlist", "created_at", "updated_at"],
     "SELECT id,user_id,stock_code,stock_name,total_shares,avg_cost,total_cost,is_watchlist,created_at,updated_at FROM user_stocks"),
    ("products", ["id", "product_type", "name", "dividend_method", "dividend_ratio", "status", "can_disable", "remark", "sort_order", "created_at", "updated_at"],
     "SELECT id,product_type,name,dividend_method,dividend_ratio,status,can_disable,remark,sort_order,created_at,updated_at FROM products"),
    ("user_products", ["id", "uid", "product_id", "status", "created_at", "updated_at"],
     "SELECT id,user_id,product_id,status,created_at,updated_at FROM user_products"),
    ("notifications", ["id", "uid", "type", "title", "content", "link", "product_name", "is_read", "created_at"],
     "SELECT id,user_id,type,title,content,link,product_name,is_read,created_at FROM notifications"),
    ("trading_notes", ["id", "uid", "stock_code", "stock_name", "title", "content", "tags", "status", "created_at", "updated_at"],
     "SELECT id,user_id,stock_code,stock_name,title,content,tags,status,created_at,updated_at FROM trading_notes"),
    ("stock_indices", ["id", "index_date", "shanghai_index", "shanghai_change", "shenzhen_index", "shenzhen_change", "chinext_index", "chinext_change", "created_at", "updated_at"],
     "SELECT id,index_date,shanghai_index,shanghai_change,shenzhen_index,shenzhen_change,chinext_index,chinext_change,created_at,updated_at FROM stock_indices"),
    ("app_versions", ["id", "version", "version_code", "platform", "file_path", "file_size", "oss_path", "update_log", "is_force", "status", "push_test", "push_early", "push_formal", "push_test_at", "push_early_at", "push_formal_at", "created_at", "updated_at"],
     "SELECT id,version,version_code,platform,file_path,file_size,oss_path,update_log,is_force,status,push_test,push_early,push_formal,push_test_at,push_early_at,push_formal_at,created_at,updated_at FROM app_versions"),
    ("file_management", ["id", "filename", "original_name", "file_path", "oss_path", "file_size", "file_type", "mime_type", "module", "uid", "is_encrypted", "app_version", "app_platform", "app_update_log", "created_at", "updated_at"],
     "SELECT id,filename,original_name,file_path,oss_path,file_size,file_type,mime_type,module,user_id,is_encrypted,app_version,app_platform,app_update_log,created_at,updated_at FROM file_management"),
    ("feedback", ["id", "mm_feedback_id", "uid", "title", "content", "type", "status", "admin_reply", "replied_at", "replied_by", "created_at", "updated_at"],
     "SELECT id,mm_feedback_id,user_id,title,content,type,status,admin_reply,replied_at,replied_by,created_at,updated_at FROM feedback"),
]

DATE_COLS = {"asset_date", "value_date", "transfer_date", "last_update", "index_date", "push_test_at", "push_early_at", "push_formal_at", "created_at", "updated_at", "confirmed_at", "delete_requested_at", "replied_at"}


def parse_env(path):
    values = {}
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        values[key.strip()] = value.strip().strip("'\"")
    return values


def mysql_rows(conn, sql):
    command = ["mysql", "-h", conn["host"], "-P", str(conn["port"]), "-u", conn["user"],
               f"--password={conn['password']}", "--batch", "--skip-column-names", conn["database"], "-e", sql]
    out = subprocess.run(command, check=True, capture_output=True, text=True).stdout
    if not out:
        return []
    rows = []
    for line in out.splitlines():
        if line == "":
            continue
        rows.append([unescape(v) for v in line.split("\t")])
    return rows


def unescape(value):
    if value == "NULL":
        return None
    out = []
    i = 0
    while i < len(value):
        if value[i] == "\\" and i + 1 < len(value):
            nxt = value[i + 1]
            mapping = {"n": "\n", "t": "\t", "r": "\r", "0": "\0", "\\": "\\"}
            out.append(mapping.get(nxt, nxt))
            i += 2
        else:
            out.append(value[i])
            i += 1
    return "".join(out)


def sql_literal(value, is_date=False):
    if value is None or (is_date and value in ("", "0000-00-00 00:00:00", "0000-00-00")):
        return "DEFAULT"
    return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--legacy-env", default="/www/wwwroot/888.zmvip.cn/.env")
    parser.add_argument("--target-env", default="/www/wwwroot/mm.zmvip.cn/888.zmvip.cn/server/.env")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    legacy = parse_env(args.legacy_env)
    target = parse_env(args.target_env)
    conn = {
        "host": legacy.get("DB_HOST", "127.0.0.1"),
        "port": legacy.get("DB_PORT", "3306"),
        "user": legacy.get("DB_USER", "888_zmvip_cn"),
        "password": legacy.get("DB_PASS", ""),
        "database": legacy.get("DB_NAME", "888_zmvip_cn"),
    }

    statements = []
    user_rows = mysql_rows(conn, "SELECT id,mm_uid,real_name,second_password,push_group,status FROM users")
    for row in user_rows:
        old_id, mm_uid, real_name, second, push_group, status = row
        uid = mm_uid if mm_uid and mm_uid not in ("0", "NULL") else old_id
        if second and second.startswith("$2y$"):
            second = "$2a$" + second[4:]
        statements.append(
            "INSERT INTO member_profiles (uid, real_name, second_password_hash, push_group, status) VALUES ("
            f"{uid}, {sql_literal(real_name)}, {sql_literal(second)}, {sql_literal(push_group)}, {status or 1}) "
            "ON CONFLICT (uid) DO UPDATE SET real_name=EXCLUDED.real_name, "
            "second_password_hash=EXCLUDED.second_password_hash, push_group=EXCLUDED.push_group, "
            "status=EXCLUDED.status, updated_at=NOW();"
        )
    counts = {"member_profiles": len(user_rows)}

    for table, columns, query in TABLES:
        rows = mysql_rows(conn, query)
        counts[table] = len(rows)
        column_sql = ", ".join(columns)
        for row in rows:
            values = []
            for column, value in zip(columns, row):
                values.append(sql_literal(value, column in DATE_COLS))
            statements.append(f"INSERT INTO {table} ({column_sql}) VALUES ({', '.join(values)}) ON CONFLICT DO NOTHING;")

    for table, _, _ in TABLES:
        statements.append(f"SELECT setval(pg_get_serial_sequence('{table}','id'), GREATEST((SELECT COALESCE(MAX(id),1) FROM {table}),1));")

    sql = "\n".join(statements)
    if args.dry_run:
        print(sql[:2000])
        print("statements", len(statements), counts)
        return
    database_url = target.get("DATABASE_URL", "")
    if not database_url:
        sys.exit("DATABASE_URL missing in target env")
    subprocess.run(["/www/server/pgsql/bin/psql", database_url, "-v", "ON_ERROR_STOP=1", "-q"],
                   input=sql, text=True, check=True)
    print("MIGRATION_OK", counts)


if __name__ == "__main__":
    main()
