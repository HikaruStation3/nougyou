# 启动后端（8080）。支付宝沙箱密钥由 backend/alipay.local.yml 提供，
# application.yml 通过 spring.config.import 自动加载；本脚本不再注入环境变量。
# 用法：powershell -ExecutionPolicy Bypass -File scripts\start-backend.ps1
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $repoRoot "backend\target\nougyou-backend-0.0.1-SNAPSHOT.jar"
$localAlipay = Join-Path $repoRoot "backend\alipay.local.yml"

if (-not (Test-Path $jar)) {
    Write-Host "未找到 JAR：$jar" -ForegroundColor Red
    Write-Host "请先打包：cd backend && mvn -s target/settings-build.xml -DskipTests package" -ForegroundColor Yellow
    exit 1
}
$alipayArg = ""
if (Test-Path $localAlipay) {
    Write-Host "已检测到 backend/alipay.local.yml，支付宝沙箱随配置自动启用" -ForegroundColor Cyan
    # 兼容未重新打包的旧 JAR：显式指定导入，避免 JAR 内 application.yml 缺少 import 声明
    $alipayArg = "--spring.config.import=optional:file:./alipay.local.yml"
} else {
    Write-Host "未找到 backend/alipay.local.yml，按未配置支付宝启动（模拟支付）" -ForegroundColor Yellow
}

$javaHome = "D:\Program Files\Java\jdk-21.0.13.1"
$java = Join-Path $javaHome "bin\java.exe"
if (-not (Test-Path $java)) {
    $java = "java"
}

Set-Location (Join-Path $repoRoot "backend")
Write-Host "启动后端：$java -jar $jar" -ForegroundColor Cyan
if ($alipayArg) {
    & $java -jar $jar $alipayArg --logging.file.name=backend.log
} else {
    & $java -jar $jar --logging.file.name=backend.log
}
