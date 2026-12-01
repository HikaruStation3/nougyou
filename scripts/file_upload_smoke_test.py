#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""文件上传模块（API-113）冒烟测试 —— 双桶版本。

覆盖：
  1. 公开桶：商品图 / 头像 / 短视频返回固定直链，匿名可访问
  2. 私有桶：身份证 / 贫困证明返回 /api/v1/files/secure/... 持久引用 + 短期签名地址
  3. 私有对象去掉签名后匿名访问必须 403；未登录访问 secure 路径必须 401
  4. 业务类型必填、取值非法、格式非法、图片超过 5MB
  5. 短视频 6MB 可通过，mp4 不能当商品图
  6. 未登录上传 401；买家无 file:delete 权限删除 403
  7. 旧版 POST /api/v1/files 兼容，并按扩展名归档到 video / product
  8. 管理员按持久引用删除后，签名地址失效

前置条件：MinIO 已在 9000 端口运行，后端已重启加载双桶配置。

用法：
  python scripts/file_upload_smoke_test.py --base http://localhost:8081
默认账号：buyer01 / farmer01 / admin，密码可用 --password 指定。
"""

import argparse
import json
import os
import random
import re
import struct
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zlib

BASE = "http://localhost:8081"
PASSWORD = "123456"
RESULTS = []


def request(method, path, token=None, body=None, content_type=None):
    if path.startswith("http"):
        url = path
    else:
        url = BASE + path
    req = urllib.request.Request(url, data=body, method=method)
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if content_type:
        req.add_header("Content-Type", content_type)
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            return resp.status, resp.read(), dict(resp.headers)
    except urllib.error.HTTPError as exc:
        return exc.code, exc.read(), dict(exc.headers)


def json_request(method, path, token=None, payload=None):
    body = json.dumps(payload).encode("utf-8") if payload is not None else None
    status, raw, _ = request(method, path, token, body, "application/json")
    try:
        data = json.loads(raw.decode("utf-8"))
    except Exception:
        data = {"raw": raw[:200].decode("utf-8", "replace")}
    return status, data


def login(username):
    status, data = json_request("POST", "/api/v1/auth/login",
                                payload={"username": username, "password": PASSWORD})
    assert status == 200 and data.get("code") == "00000", f"{username} 登录失败：{status} {data}"
    return data["data"]["accessToken"]


def multipart(fields, filename, content, content_type):
    boundary = "----nougyou" + uuid.uuid4().hex
    lines = []
    for key, value in fields.items():
        lines.append(f"--{boundary}\r\nContent-Disposition: form-data; name=\"{key}\"\r\n\r\n{value}\r\n")
    head = "".join(lines)
    head += (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; "
             f"filename=\"{filename}\"\r\nContent-Type: {content_type}\r\n\r\n")
    payload = head.encode("utf-8") + content + f"\r\n--{boundary}--\r\n".encode("utf-8")
    return payload, f"multipart/form-data; boundary={boundary}"


def upload(token, filename, content, content_type, biz_type=None, path="/api/v1/files/upload"):
    fields = {"bizType": biz_type} if biz_type is not None else {}
    body, ctype = multipart(fields, filename, content, content_type)
    status, raw, _ = request("POST", path, token, body, ctype)
    try:
        data = json.loads(raw.decode("utf-8"))
    except Exception:
        data = {"raw": raw[:200].decode("utf-8", "replace")}
    return status, data


def make_png(width, height, seed=None):
    """生成合法 PNG；seed 有值时用不可压缩像素把体积做大。"""
    rnd = random.Random(seed)
    rows = []
    for _ in range(height):
        if seed is None:
            rows.append(b"\x00" + bytes([120, 160, 90]) * width)
        else:
            rows.append(b"\x00" + rnd.randbytes(width * 3))
    raw = b"".join(rows)
    compressed = zlib.compress(raw, 6)

    def chunk(tag, payload):
        return struct.pack(">I", len(payload)) + tag + payload + struct.pack(
            ">I", zlib.crc32(tag + payload) & 0xFFFFFFFF)

    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", compressed)
            + chunk(b"IEND", b""))


def make_mp4(size):
    return b"\x00\x00\x00\x18ftypmp42\x00\x00\x00\x00mp42isom" + os.urandom(size)


def strip_signature(url):
    """去掉预签名参数，得到对象直链。"""
    return urllib.parse.urlsplit(url)._replace(query="").geturl()


def check(name, condition, detail=""):
    RESULTS.append((name, bool(condition), detail))
    flag = "PASS" if condition else "FAIL"
    print(f"[{flag}] {name}" + (f" · {detail}" if detail else ""))
    return condition


def main():
    global BASE, PASSWORD
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default=BASE)
    parser.add_argument("--password", default=PASSWORD)
    args = parser.parse_args()
    BASE = args.base.rstrip("/")
    PASSWORD = args.password

    print(f"目标环境：{BASE}")
    buyer = login("buyer01")
    farmer = login("farmer01")
    admin = login("admin")

    small_png = make_png(64, 64)
    big_png = make_png(1500, 1500, seed=7)
    mp4_6m = make_mp4(6 * 1024 * 1024)
    print(f"测试素材：png {len(small_png) / 1024:.1f}KB / 大图 {len(big_png) / 1024 / 1024:.2f}MB "
          f"/ mp4 {len(mp4_6m) / 1024 / 1024:.1f}MB")

    created = []

    # 1. 私有桶：贫困证明、身份证
    status, data = upload(buyer, "poverty.png", small_png, "image/png", "proof")
    proof = data.get("data") or {}
    proof_path = proof.get("path")
    if check("买家上传贫困证明", status == 200 and data.get("code") == "00000",
             f"{status} {data.get('msg')}"):
        created.append(proof_path)
        check("贫困证明返回私有引用",
              re.match(r"^/api/v1/files/secure/proof/\d{4}/\d{2}/[0-9a-f-]+\.png$",
                       proof_path or "") is not None, proof_path or "")
        check("私有文件标记 privateFile=true", proof.get("privateFile") is True,
              str(proof.get("privateFile")))
        check("私有文件返回签名地址",
              str(proof.get("url", "")).startswith("http") and "X-Amz-Signature" in str(proof.get("url")),
              str(proof.get("url"))[:80])

    status, data = upload(buyer, "idcard.png", small_png, "image/png", "idcard")
    idcard = data.get("data") or {}
    idcard_path = idcard.get("path")
    if check("买家上传身份证", status == 200 and data.get("code") == "00000",
             f"{status} {data.get('msg')}"):
        created.append(idcard_path)
        check("身份证返回私有引用", "/api/v1/files/secure/idcard/" in (idcard_path or ""),
              idcard_path or "")

    # 2. 私有访问控制
    if proof.get("url"):
        status, raw, _ = request("GET", proof["url"])
        check("签名地址可访问", status == 200 and len(raw) == len(small_png),
              f"{status} {len(raw)}B")
        status, _, _ = request("GET", strip_signature(proof["url"]))
        check("去掉签名后匿名访问 403", status == 403, str(status))
    if proof_path:
        status, _, _ = request("GET", proof_path)
        check("未登录访问 secure 路径 401", status == 401, str(status))

    # 3. 公开桶
    status, data = upload(admin, "product.png", small_png, "image/png", "product")
    product = data.get("data") or {}
    product_path = product.get("path")
    if check("管理员上传商品图", status == 200 and data.get("code") == "00000",
             f"{status} {data.get('msg')}"):
        created.append(product_path)
        check("商品图返回公开直链", "/nougyou/product/" in (product_path or ""), product_path or "")
        check("公开文件 path 与 url 相同", product_path == product.get("url"),
              f"path={product_path} url={product.get('url')}")
        status, raw, _ = request("GET", product_path)
        check("公开直链匿名可访问", status == 200 and len(raw) == len(small_png), str(status))

    status, data = upload(farmer, "avatar.png", small_png, "image/png", "avatar")
    if check("商家上传头像", status == 200 and data.get("code") == "00000",
             f"{status} {data.get('msg')}"):
        avatar = data["data"]
        created.append(avatar.get("path"))
        check("头像归档到公开桶 avatar 目录", "/nougyou/avatar/" in (avatar.get("path") or ""),
              avatar.get("path") or "")

    # 4. 参数与类型校验
    status, data = upload(buyer, "poverty.png", small_png, "image/png", None)
    check("bizType 必填", status == 200 and data.get("code") == "A0400", data.get("msg", ""))

    status, data = upload(buyer, "poverty.png", small_png, "image/png", "unknown")
    check("bizType 取值非法", status == 200 and data.get("code") == "A0400", data.get("msg", ""))

    status, data = upload(buyer, "note.txt", b"hello", "text/plain", "product")
    check("商品图拒绝 txt", status == 200 and data.get("code") == "A0400", data.get("msg", ""))

    status, data = upload(buyer, "big.png", big_png, "image/png", "product")
    check("图片超过 5MB 被拒", status == 200 and data.get("code") == "A0400", data.get("msg", ""))

    status, data = upload(buyer, "clip.mp4", mp4_6m, "video/mp4", "product")
    check("mp4 不能当商品图", status == 200 and data.get("code") == "A0400", data.get("msg", ""))

    # 5. 短视频 6MB 可以通过
    status, data = upload(buyer, "clip.mp4", mp4_6m, "video/mp4", "video")
    video = data.get("data") or {}
    if check("买家上传 6MB 短视频", status == 200 and data.get("code") == "00000",
             f"{status} {data.get('msg')}"):
        created.append(video.get("path"))
        check("短视频归档到公开桶 video 目录", "/nougyou/video/" in (video.get("path") or ""),
              video.get("path") or "")
        check("短视频 MIME 为 video/mp4", video.get("contentType") == "video/mp4",
              str(video.get("contentType")))

    # 6. 鉴权
    status, data = upload(None, "poverty.png", small_png, "image/png", "proof")
    check("未登录上传返回 401", status == 401, f"{status} {data.get('code')}")

    if proof_path:
        status, data = json_request(
            "DELETE", f"/api/v1/files?filePath={urllib.parse.quote(proof_path, safe='')}", buyer)
        check("买家无删除权限返回 403", status == 403, f"{status} {data.get('code')}")

    # 7. 旧版接口兼容
    status, data = upload(admin, "legacy-video.mp4", mp4_6m, "video/mp4", path="/api/v1/files")
    legacy_video = data.get("data") or {}
    if check("旧版接口可传 mp4", status == 200 and data.get("code") == "00000",
             f"{status} {data.get('msg')}"):
        created.append(legacy_video.get("url"))
        check("旧版 mp4 归入 video 目录",
              str(legacy_video.get("objectName", "")).startswith("video/"),
              str(legacy_video.get("objectName")))

    status, data = upload(admin, "legacy.png", small_png, "image/png", path="/api/v1/files")
    legacy_png = data.get("data") or {}
    if check("旧版接口可传图片", status == 200 and data.get("code") == "00000",
             f"{status} {data.get('msg')}"):
        created.append(legacy_png.get("url"))
        check("旧版图片归入 product 目录",
              str(legacy_png.get("objectName", "")).startswith("product/"),
              str(legacy_png.get("objectName")))

    # 8. 管理员删除私有文件后签名地址失效
    if proof_path and proof.get("url"):
        status, data = json_request(
            "DELETE", f"/api/v1/files?filePath={urllib.parse.quote(proof_path, safe='')}", admin)
        check("管理员删除私有文件", status == 200 and data.get("code") == "00000",
              f"{status} {data.get('msg')}")
        status, _, _ = request("GET", proof["url"])
        check("删除后签名地址失效", status == 404, str(status))
        if proof_path in created:
            created.remove(proof_path)

    # 收尾：清理本次上传的其余文件
    for path in [item for item in created if item]:
        json_request("DELETE", f"/api/v1/files?filePath={urllib.parse.quote(path, safe='')}", admin)

    passed = sum(1 for _, ok, _ in RESULTS if ok)
    total = len(RESULTS)
    print(f"\n结果：{passed}/{total} 通过")
    if passed != total:
        print("失败项：")
        for name, ok, detail in RESULTS:
            if not ok:
                print(f"  - {name} · {detail}")
    return 0 if passed == total else 1


if __name__ == "__main__":
    sys.exit(main())
