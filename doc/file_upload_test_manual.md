# 文件上传模块测试手册（API-113）

> 对应需求：FR-013（入驻申请需上传身份证、贫困证明）；接口文档 sheet「接口清单」第 113 行。
> 适用范围：买家、农户商家、管理员三类角色；身份证、贫困证明、商品图、头像、短视频统一走本接口。

---

## 1. 模块范围

| 项 | 内容 |
| --- | --- |
| 上传接口 | `POST /api/v1/files/upload`（multipart/form-data） |
| 必填参数 | `file` 文件；`bizType` 业务类型 |
| 业务类型 | `idcard` 身份证 / `proof` 贫困证明 / `product` 商品图 / `video` 短视频 / `avatar` 头像 |
| 返回结构 | `{ url, path, privateFile, bizType, name, size, contentType }`（UploadVO） |
| 存储 | 双桶：公开内容进 `nougyou`（固定直链），身份证/贫困证明进 `nougyou-private`（私有，读时下发 2 小时签名地址） |
| 目录规则 | `{bizType}/{yyyy}/{MM}/{uuid}.{ext}`，例如 `proof/2026/11/xxxx.png` |
| 删除接口 | `DELETE /api/v1/files?filePath={path}`，仅 `file:delete`（管理员、商家） |
| 兼容接口 | `POST /api/v1/files` 保留旧调用：mp4 归 `video/`，图片归 `product/`，均进公开桶 |

### 1.1 校验规则

| bizType | 允许格式 | 单文件上限 | 存储桶 | 说明 |
| --- | --- | --- | --- | --- |
| idcard | jpg / jpeg / png | 5MB | 私有 | 身份证正反面 |
| proof | jpg / jpeg / png | 5MB | 私有 | 贫困证明，入驻申请必传 |
| product | jpg / jpeg / png | 5MB | 公开 | 商品图集、农家乐图片、封面、售后凭证 |
| video | mp4 | 100MB | 公开 | 短视频，容器上限同为 100MB |
| avatar | jpg / jpeg / png | 5MB | 公开 | 用户头像 |

统一错误口径：业务校验失败返回 HTTP 200 + `code=A0400`；未登录 401 + `A0230`；无权限 403 + `A0301`；超过 multipart 上限返回 HTTP 413 + `A0400`。

---

## 2. 接口用例与实测结果

测试环境：`http://localhost:8081`（`--nougyou.captcha.enabled=false`），MinIO 已启动（9000/9001），公开桶 `nougyou` + 私有桶 `nougyou-private`。
测试脚本：`python scripts/file_upload_smoke_test.py --base http://localhost:8081`
实测结果：**31 / 31 通过**（2026-12-01）。

| # | 用例 | 请求要点 | 预期 | 实测 |
| --- | --- | --- | --- | --- |
| 1 | 买家上传贫困证明 | buyer01，`bizType=proof`，png | 200，`path=/api/v1/files/secure/proof/2026/12/...`，`privateFile=true` | ✅ |
| 2 | 私有签名地址可访问 | GET 返回的 `url` | 200，字节数一致 | ✅ 179B |
| 3 | 去掉签名匿名访问 | GET `url` 去掉 `X-Amz-*` 参数 | **403** | ✅ |
| 4 | 未登录访问 secure 路径 | GET `/api/v1/files/secure/...` | **401** | ✅ |
| 5 | 买家上传身份证 | buyer01，`bizType=idcard` | 200，`path` 含 `/secure/idcard/` | ✅ |
| 6 | 管理员上传商品图 | admin，`bizType=product` | 200，`path` 含 `/nougyou/product/`，`path==url` | ✅ |
| 7 | 公开直链匿名访问 | GET 商品图 `path` | 200 | ✅ |
| 8 | 商家上传头像 | farmer01，`bizType=avatar` | 200，归公开桶 `avatar/` | ✅ |
| 9 | bizType 必填 | 不传 `bizType` | `A0400`「请选择文件业务类型」 | ✅ |
| 10 | bizType 非法 | `bizType=unknown` | `A0400`「不支持的业务类型」 | ✅ |
| 11 | 图片拒绝非图片 | `bizType=product`，txt | `A0400`「仅支持 jpg/jpeg/png」 | ✅ |
| 12 | 图片超 5MB | `bizType=product`，6.44MB png | `A0400`「不能超过 5MB」 | ✅ |
| 13 | mp4 不能当商品图 | `bizType=product`，mp4 | `A0400` 格式错误 | ✅ |
| 14 | 短视频 6MB 可上传 | `bizType=video`，6MB mp4 | 200，归公开桶 `video/` | ✅ `video/mp4` |
| 15 | 未登录上传 | 不带令牌 | 401 `A0230` | ✅ |
| 16 | 买家删除文件 | buyer01 调 DELETE | 403 `A0301`（买家只有 `file:upload`） | ✅ |
| 17 | 旧接口 mp4 | `POST /api/v1/files` | 200，`objectName` 以 `video/` 开头 | ✅ |
| 18 | 旧接口图片 | `POST /api/v1/files` | 200，`objectName` 以 `product/` 开头 | ✅ |
| 19 | 管理员删除私有文件 | DELETE `path` | 200，随后签名地址返回 **404** | ✅ |

> 敏感材料没有本地兜底：MinIO 不可用时 `bizType=idcard/proof` 会直接返回「对象存储不可用」，不会把证件写到磁盘。

---

## 3. 页面操作路径

### 3.1 管理端「工具箱 → 文件上传」

1. `pnpm dev` 启动管理端（3000），admin 登录。
2. 左侧菜单：**工具箱 → 文件上传**（组件 `views/system/file/index.vue`，菜单权限 `file:upload:menu`）。
3. 页面左侧选择业务类型（身份证 / 贫困证明 / 商品图 / 短视频 / 头像），下方会显示该类型的格式与大小提示。
4. 拖拽或点击上传：
   - 客户端先校验扩展名与大小，不符合直接 toast，不发请求；
   - 上传中显示百分比进度；
   - 成功后右侧展示预览（图片可点击放大，视频可播放）、文件名、大小、MIME、**存储引用**、**访问权限**。
5. 点击「复制引用」拿到的是库表应保存的值：公开文件是 `http://localhost:9000/nougyou/...` 固定直链；私有文件是 `/api/v1/files/secure/...`，本身不可直接打开，预览用的签名地址 2 小时后失效。
6. 有 `file:delete` 时可删除，删除后对象与引用立即失效。
7. 本次会话上传的文件会出现在「本次上传记录」表中（仅前端内存，刷新即清空），私有文件会标「私有」标签。

> 公开文件是绝对地址（9000 端口直连），不需要前端代理前缀；历史 `/api/...` 本地地址仍由 `mediaUrl()` 补 `/dev-api`。

### 3.2 门户「加入我们」上传证明材料

1. `npm run dev` 启动门户（3100），使用未入驻的买家账号登录（如 buyer01；已是商家会提示无需重复提交）。
2. 进入 **加入我们**，表单「证件材料」区有三个上传位：身份证正面、身份证反面、贫困证明。
3. 贫困证明为必填：不上传直接提交，表单提示「请上传贫困证明」。
4. 上传成功后表单显示「已上传」占位（私有材料不回显原图，避免把签名地址写进页面）；提交申请后，管理员在 **入驻审核 → 详情/审核 → 材料** 中看到的是后端实时下发的签名地址，可直接放大查看。
5. 支持 jpg / jpeg / png，单张 ≤5MB；格式或大小不符会在选择文件时被拦截。

### 3.3 门户其他入口

| 入口 | 页面 | bizType |
| --- | --- | --- |
| 商家 → 我的农产品 → 新增/编辑 → 商品图集 | `MerchantProducts.vue` | product |
| 商家 → 我的农家乐 → 封面/图集 | `MerchantProjects.vue` | product |
| 商家 → 短视频 → 发布（视频 / 封面） | `MerchantVideos.vue` | video / product |
| 管理端 → 个人中心 → 头像 | `views/profile/index.vue` | avatar |

---

## 4. 关键口径与常见坑

1. **买家必须有 `file:upload`**：原 `BUYER_PERMISSION_CODES` 没有该权限，买家上传证明材料会 403。已补入 `DataInitializer`，并在 `zhongshan_farm_init.sql` 的买家角色权限中补 `(2,13)`；旧库启动后端会自动补齐，无需手工刷库。
2. **bizType 不传不会走默认值**：接口文档标注必填，服务端返回 `A0400`，避免材料被错误归档到商品目录。
3. **视频上限 100MB 是两道**：业务层校验 `file.getSize()`，Spring multipart 也会在进 Controller 前拦截，已在全局异常处理里统一成「文件大小超过 100MB 上限」（HTTP 413）。
4. **旧接口仍可用**：门户历史页面与短视频上传仍可能调用 `POST /api/v1/files`，该入口按扩展名自动归类，不要删除。
5. **MIME 不信任客户端**：服务端按扩展名映射 `image/jpeg`、`image/png`、`video/mp4` 写入对象存储，避免把 html 伪装成图片直出。
6. **私有材料不回显、不落盘**：`idcard` / `proof` 只进私有桶，业务表存 `/api/v1/files/secure/...`；读取时由 `FarmerApplyService` 换成 2 小时签名地址。MinIO 不可用时这两类上传直接报错，不会退回本地磁盘。
7. **公开文件才允许本地兜底**：`product` / `avatar` / `video` 在 MinIO 不可用时落 `backend/uploads`，返回 `/api/v1/files/local/...`；启动 MinIO 后新文件走 `http://localhost:9000/nougyou/{biz}/...`，两种地址可共存。
8. **删除是物理删除**：按 `path` 判断桶（secure → 私有桶，本地前缀 → 磁盘，其余 → 公开桶），对象立即移除，历史 URL 失效；演示时不要删除种子数据引用的图片。
9. **本模块没有文件表**：接口文档未定义文件列表/下载接口，上传记录只在管理端页面内存中展示；如后续需要「文件库」再补表与列表接口。
10. **售后凭证用 `product`**：`proof` 已专指贫困证明（私有），售后图片改为公开桶，避免后台售后列表裂图。

---

## 5. 一分钟自检

```bash
# 1. 后端编译
JAVA_HOME="D:/Program Files/Java/jdk-21.0.13.1" \
  "D:/Program Files/Apache/maven/bin/mvn.cmd" -o -f backend/pom.xml compile

# 2. 启动免验证码测试实例
#    mvn -o -f backend/pom.xml spring-boot:run \
#    -Dspring-boot.run.arguments="--server.port=8081 --nougyou.captcha.enabled=false"

# 3. 跑冒烟
python scripts/file_upload_smoke_test.py --base http://localhost:8081

# 4. 前端构建
cd portal && npm run build
cd ../frontend && npm run build-only
```

预期：脚本输出 `结果：31/31 通过`；两个前端构建均成功。

---

## 6. 手工验收清单（MinIO 双桶）

### 6.1 环境前提

| 服务 | 地址 | 说明 |
| --- | --- | --- |
| MinIO API | http://localhost:9000 | 健康检查 `/minio/health/live` 返回 200 |
| MinIO 控制台 | http://localhost:9001 | `minioadmin / minioadmin` |
| 后端 | http://localhost:8080 | 图形验证码开启，登录需填 |
| 管理端 | http://localhost:3000 | 走 `/dev-api` 代理 |
| 门户 | http://localhost:3100 | 走 `/api` 代理 |

账号：`admin` / `farmer01` / `buyer01`，密码均为 `123456`。

### 6.2 迁移结果（先看这一层，1 分钟）

1. 打开 http://localhost:9001 → Buckets，应看到 `nougyou`（68 objects / 22MiB）与 `nougyou-private`（9 objects / 297KiB）。
2. 门户首页 http://localhost:3100，政策、资讯、商品图正常显示；F12 → Network 中图片地址为 `http://localhost:9000/nougyou/seed/img/...`，状态 200。
3. 管理端「商品审核 / 项目审核 / 视频审核 / 售后处理」四个列表，缩略图不应裂图。

### 6.3 公开上传（`product` / `avatar` / `video`）

管理端「工具箱 → 文件上传」，业务类型选「商品图」，上传一张 jpg：

| 检查点 | 预期 |
| --- | --- |
| 结果区地址 | `http://localhost:9000/nougyou/product/2026/12/{uuid}.jpg` |
| 预览 / 新窗口打开 | 正常显示原图 |
| 复制链接到无痕窗口 | 仍可打开（公开桶匿名读） |
| 记录表「存储」列 | 公开 |

门户「商家中心 → 商品管理」上传图集并提交，管理端「商品审核」应能看到该图。

### 6.4 私有上传（`idcard` / `proof`）

1. 门户「加入我们」，上传身份证正反面与贫困证明。
2. 上传完成后卡片显示「已上传」占位，**不回显原图**（这是有意设计）。
3. 提交申请后查库：`farmer_apply` 三个字段应为 `/api/v1/files/secure/{object}`，不是 `http://` 开头。
4. 管理端「入驻审核 → 详情」：三张缩略图可点击放大；复制图片地址应为 `http://localhost:9000/nougyou-private/...?X-Amz-Algorithm=...&X-Amz-Signature=...`。
5. 把 URL 中全部 `?X-Amz-*` 参数删掉直接访问 → **403**。
6. 无痕窗口（未登录）访问 `http://localhost:8080/api/v1/files/secure/{object}` → **401**。
7. MinIO 控制台 `nougyou-private` 桶内应看到 `idcard/`、`proof/` 目录下的对象。

> 签名有效期 2 小时。若打开报 403，刷新一次列表重新取签名即可。

### 6.5 删除

1. 管理端文件页上传一张商品图 → 点「删除」→ 再打开原链接应为 **404**，控制台对应对象消失。
2. 业务类型选「身份证」上传一张 → 同样删除 → 签名地址立即 404，`nougyou-private` 中对象消失。

### 6.6 回归项

| 场景 | 入口 | 预期 |
| --- | --- | --- |
| 旧版上传接口 | 门户「短视频发布」传视频 + 封面 | 200，桶内落到 `video/`、`product/` |
| 售后凭证 | 门户订单详情 → 申请售后传图 | 后台售后列表图片正常（公开桶） |
| 头像 | 管理端个人中心换头像 | 顶栏头像更新，桶内 `avatar/` 新增对象 |
| 富文本配图 | 管理端政策/资讯正文插入图片 | 编辑器内正常显示，地址为公开桶直链 |

### 6.7 常见异常对照

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 全站图片裂图、9000 连接被拒 | MinIO 未启动 | 运行 `scripts/start-minio.ps1` |
| 入驻上传报「对象存储不可用」 | 私有桶写入失败（MinIO 未起） | 同上，敏感文件不会落本地 |
| 管理端看证件 403 | 签名超过 2 小时 | 刷新列表重新取签名 |
| 登录一直转圈 | MySQL 服务停止 | 启动 `MySQL80` 服务 |
| 管理端个别列表裂图 | 页面用了裸 `:src`，未走 `mediaUrl` | 已知历史问题，改页面即可 |
