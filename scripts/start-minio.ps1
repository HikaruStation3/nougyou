# 启动本地 MinIO（公开桶 nougyou + 私有桶 nougyou-private）
# 用法：powershell -ExecutionPolicy Bypass -File scripts\start-minio.ps1
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$minioExe = "D:\ART\minio\bin\minio.exe"
$dataDir = Join-Path $repoRoot ".minio-data"

if (-not (Test-Path $minioExe)) {
    Write-Host "未找到 minio.exe：$minioExe" -ForegroundColor Red
    Write-Host "可下载：https://dl.minio.org.cn/server/minio/release/windows-amd64/minio.exe"
    exit 1
}
if (-not (Test-Path $dataDir)) {
    New-Item -ItemType Directory -Path $dataDir | Out-Null
}

$env:MINIO_ROOT_USER = "minioadmin"
$env:MINIO_ROOT_PASSWORD = "minioadmin"

Write-Host "MinIO 数据目录：$dataDir"
Write-Host "API: http://localhost:9000    Console: http://localhost:9001"
& $minioExe server $dataDir --address ":9000" --console-address ":9001"
