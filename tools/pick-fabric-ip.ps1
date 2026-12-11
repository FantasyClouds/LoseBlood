# 刷新 gradle/hosts-zh.txt 里 fabric 域名指向的 IP（重新实测速度）。
#
# 什么时候用：构建卡在下载、或 hosts 文件里的 IP 过期（表现为连不上/很慢）。
# 等价于删掉文件后跑一次 tools/gw.ps1。

$ErrorActionPreference = 'Stop'
$gw = Join-Path $PSScriptRoot 'gw.ps1'
$hostsFile = Join-Path (Split-Path -Parent $PSScriptRoot) 'gradle/hosts-zh.txt'

if (Test-Path $hostsFile) { Remove-Item $hostsFile -Force }
Write-Host '已删除旧 hosts 快照，重新生成（会实测各 IP 速度）…' -ForegroundColor Cyan
& $gw help
