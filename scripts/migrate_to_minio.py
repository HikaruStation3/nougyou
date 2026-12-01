#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
把库内的图片/视频地址迁移到 MinIO。

规则：
  1. /api/v1/files/local/idcard|proof/...  -> /api/v1/files/secure/...      （私有桶引用）
  2. /api/v1/files/local/其他/...          -> http://host/bucket/其他/...    （公开桶直链）
  3. /img/...                              -> http://host/bucket/seed/img/...
  4. /api/v1/media/demo/...                -> /api/v1/files/secure/seed/demo/...（演示证件占位图，私有）
  5. /api/v1/media/其他/...                -> http://host/bucket/seed/media/...
  6. 非法值（如 "1"、"/upload/..."）        -> NULL 或从列表中剔除

幂等：已经是 http://host/ 开头的值原样保留。

用法：
  python scripts/migrate_to_minio.py            # 预演，只打印将要修改的记录
  python scripts/migrate_to_minio.py --apply    # 实际写库
"""

import argparse
import os
import sys

import pymysql

MINIO_ENDPOINT = os.getenv("MINIO_ENDPOINT", "http://localhost:9000")
PUBLIC_BUCKET = os.getenv("MINIO_BUCKET", "nougyou")
PRIVATE_BUCKET = os.getenv("MINIO_PRIVATE_BUCKET", "nougyou-private")
PUBLIC_PREFIX = f"{MINIO_ENDPOINT}/{PUBLIC_BUCKET}/"

DB = dict(
    host=os.getenv("MYSQL_HOST", "127.0.0.1"),
    port=int(os.getenv("MYSQL_PORT", "3306")),
    user=os.getenv("MYSQL_USER", "root"),
    password=os.getenv("MYSQL_PASSWORD", "123456"),
    database=os.getenv("MYSQL_DB", "nougyou"),
    charset="utf8mb4",
)

# 表 -> [(字段, 是否逗号分隔的多值, 是否允许非法值置空)]
TARGETS = {
    "product": [("cover", False, True), ("images", True, True)],
    "cms_news": [("cover", False, True)],
    "cms_policy": [("cover", False, True)],
    "farm_project": [("cover", False, True), ("images", True, True)],
    "video": [("cover", False, True), ("video_url", False, True)],
    "sys_user": [("avatar", False, True)],
    # 分类图标允许直接写 Element Plus 图标名，非路径值不能当成脏数据
    "product_category": [("icon", False, False)],
    "farmer_apply": [
        ("id_card_front", False, True),
        ("id_card_back", False, True),
        ("poverty_proof", False, True),
    ],
    "after_sale": [("images", True, True)],
}

LOCAL_PREFIX = "/api/v1/files/local/"
SECURE_PREFIX = "/api/v1/files/secure/"
MEDIA_PREFIX = "/api/v1/media/"
IMG_PREFIX = "/img/"


def convert_token(token: str):
    """返回 (新值, 是否非法)。已是迁移后的地址原样返回。"""
    token = token.strip()
    if not token:
        return token, False
    if token.startswith(MINIO_ENDPOINT + "/"):
        return token, False
    if token.startswith(LOCAL_PREFIX):
        rest = token[len(LOCAL_PREFIX):]
        if rest.startswith("idcard/") or rest.startswith("proof/"):
            return SECURE_PREFIX + rest, False
        return PUBLIC_PREFIX + rest, False
    if token.startswith(MEDIA_PREFIX + "demo/"):
        return SECURE_PREFIX + "seed/demo/" + token[len(MEDIA_PREFIX + "demo/"):], False
    if token.startswith(MEDIA_PREFIX):
        return PUBLIC_PREFIX + "seed/media/" + token[len(MEDIA_PREFIX):], False
    if token.startswith(IMG_PREFIX):
        return PUBLIC_PREFIX + "seed/img/" + token[len(IMG_PREFIX):], False
    if token.startswith("http://") or token.startswith("https://"):
        return token, False
    return token, True


def convert_value(value: str, multi: bool, clean_invalid: bool):
    if value is None:
        return None
    if not multi:
        new, invalid = convert_token(value)
        if invalid and clean_invalid:
            return None
        return new if new != value else value
    tokens = [t for t in value.split(",") if t.strip()]
    converted = []
    for token in tokens:
        new, invalid = convert_token(token)
        if invalid and clean_invalid:
            continue
        converted.append(new)
    return ",".join(converted) if converted else None


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--apply", action="store_true", help="实际写库；不加则只预演")
    args = parser.parse_args()

    conn = pymysql.connect(**DB)
    changed_total = 0
    try:
        with conn.cursor() as cur:
            for table, columns in TARGETS.items():
                for column, multi, clean_invalid in columns:
                    cur.execute(f"SELECT id, `{column}` FROM `{table}`")
                    rows = cur.fetchall()
                    updates = []
                    for row_id, value in rows:
                        new_value = convert_value(value, multi, clean_invalid)
                        if new_value != value:
                            updates.append((new_value, row_id, value))
                    if not updates:
                        continue
                    print(f"\n[{table}.{column}] 需修改 {len(updates)} 条")
                    for new_value, row_id, old_value in updates[:8]:
                        print(f"  id={row_id}: {old_value!r} -> {new_value!r}")
                    if len(updates) > 8:
                        print(f"  ... 其余 {len(updates) - 8} 条")
                    changed_total += len(updates)
                    if args.apply:
                        cur.executemany(
                            f"UPDATE `{table}` SET `{column}`=%s WHERE id=%s",
                            [(new_value, row_id) for new_value, row_id, _ in updates],
                        )
        if args.apply:
            conn.commit()
            print(f"\n已提交，共更新 {changed_total} 条。")
        else:
            print(f"\n预演结束，共 {changed_total} 条待更新；加 --apply 执行。")
    finally:
        conn.close()


if __name__ == "__main__":
    sys.exit(main())
