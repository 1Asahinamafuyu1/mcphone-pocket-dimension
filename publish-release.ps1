#Requires -Version 5.1
<#
    用 GitHub API 创建 Release，并把 release\ 里的 jar 传上去。

    前提：源码已经 push 过（先跑「一键上传到GitHub.bat」），并且准备一个
    有 repo 权限的 Personal Access Token：https://github.com/settings/tokens

    用法：
        双击「发布Release.bat」
        powershell -NoProfile -ExecutionPolicy Bypass -File .\publish-release.ps1
        powershell -NoProfile -ExecutionPolicy Bypass -File .\publish-release.ps1 -Prerelease   # 发成预发布

    注意：$ErrorActionPreference 保持 Continue。curl 会把进度和普通状态写到 stderr，
    Stop 模式下会被当成致命错误，脚本第一行就崩。
#>
param(
    [switch]$Prerelease
)

$ErrorActionPreference = 'Continue'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $here

Write-Host '=== GitHub Release + jar 上传 ===' -ForegroundColor Cyan

# ---------- jar ----------
$jarDir = Join-Path $here 'release'
if (-not (Test-Path $jarDir)) { $jarDir = $here }
$jar = Get-ChildItem $jarDir -Filter '*.jar' | Where-Object { $_.Name -notmatch 'sources|javadoc' } | Select-Object -First 1
if (-not $jar) {
    Write-Host 'release\ 里没有 jar。先把 build\libs 的产物放进去。' -ForegroundColor Red
    Read-Host '按回车关闭' | Out-Null
    exit 1
}

$version = '1.0.0'
if ($jar.BaseName -match '(\d+\.\d+\.\d+)') { $version = $Matches[1] }
$tag = "v$version"

# ---------- owner/repo：从 .git\config 读，读不到就问 ----------
$slug = ''
$configPath = Join-Path $here '.git\config'
if (Test-Path $configPath) {
    $cfg = Get-Content $configPath -Raw
    if ($cfg -match '(?ms)\[remote "origin"\][^\[]*?url\s*=\s*(\S+)') {
        $slug = $Matches[1].Trim() -replace '^.*github\.com[:/]', '' -replace '\.git$', ''
    }
}
if (-not $slug) {
    Write-Host '没读到远端地址（还没 push 过？）。' -ForegroundColor Yellow
    Write-Host '格式：用户名/仓库名，例如 someone/mcphone-pocket-dimension' -ForegroundColor Yellow
    $slug = Read-Host 'owner/repo'
}
if (-not $slug) {
    Write-Host '没有仓库信息，什么都没做。' -ForegroundColor Red
    Read-Host '按回车关闭' | Out-Null
    exit 1
}

Write-Host ('仓库 {0}   tag {1}   jar {2}' -f $slug, $tag, $jar.Name) -ForegroundColor Green

# ---------- token ----------
$token = $env:GITHUB_TOKEN
if (-not $token) {
    Write-Host 'Token 需要 repo 权限。粘贴时不会显示内容。' -ForegroundColor Yellow
    $secure = Read-Host 'Token' -AsSecureString
    $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { $token = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr) }
    finally { [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
    if ($token -and $token.Length -ge 8) {
        Write-Host ('收到 {0} 个字符，末四位 {1}' -f $token.Length, $token.Substring($token.Length - 4)) -ForegroundColor DarkGray
    } elseif ($token) {
        Write-Host ('只有 {0} 个字符，看起来不像 token。' -f $token.Length) -ForegroundColor Yellow
    }
}
if (-not $token) {
    Write-Host '没有 token，什么都没做。' -ForegroundColor Red
    Read-Host '按回车关闭' | Out-Null
    exit 1
}

$headers = @{
    Authorization = "Bearer $token"
    Accept        = 'application/vnd.github+json'
}

function Show-ApiError($err) {
    $detail = $err.ErrorDetails.Message
    if (-not $detail) { $detail = $err.Exception.Message }
    Write-Host $detail -ForegroundColor DarkYellow
}

# ---------- 已有同名 Release？ ----------
$existing = $null
try {
    $list = Invoke-RestMethod -Method Get -Uri "https://api.github.com/repos/$slug/releases?per_page=100" -Headers $headers
    $existing = $list | Where-Object { $_.tag_name -eq $tag } | Select-Object -First 1
} catch {
    Write-Host '列出现有 Release 失败，服务器说：' -ForegroundColor Red
    Show-ApiError $_
    Read-Host '按回车关闭' | Out-Null
    exit 1
}

$changelog = ''
$changelogPath = Join-Path $here 'CHANGELOG.md'
if (Test-Path $changelogPath) { $changelog = Get-Content $changelogPath -Raw -Encoding UTF8 }

$isPre = [bool]$Prerelease
$payload = @{
    tag_name   = $tag
    name       = "MCphone: Pocket Dimension $version"
    body       = $changelog
    draft      = $false
    prerelease = $isPre
}
$json  = $payload | ConvertTo-Json -Depth 5 -Compress
# PS 5.1 默认按 ASCII 编码请求体，中文会变成问号、GitHub 回 422。必须显式 UTF-8。
$bytes = [System.Text.Encoding]::UTF8.GetBytes($json)

$release = $null
if ($existing) {
    Write-Host ('{0} 的 Release 已存在（id {1}），改成更新它。' -f $tag, $existing.id) -ForegroundColor Yellow
    try {
        $release = Invoke-RestMethod -Method Patch -Uri "https://api.github.com/repos/$slug/releases/$($existing.id)" `
            -Headers $headers -Body $bytes -ContentType 'application/json; charset=utf-8'
    } catch {
        Write-Host '更新失败，服务器说：' -ForegroundColor Red
        Show-ApiError $_
        Read-Host '按回车关闭' | Out-Null
        exit 1
    }
} else {
    Write-Host '正在创建 Release……' -ForegroundColor Yellow
    try {
        $release = Invoke-RestMethod -Method Post -Uri "https://api.github.com/repos/$slug/releases" `
            -Headers $headers -Body $bytes -ContentType 'application/json; charset=utf-8'
    } catch {
        Write-Host '创建失败，服务器说：' -ForegroundColor Red
        Show-ApiError $_
        Write-Host ''
        Write-Host '如果提示 tag 不存在，先手动推一次 tag：git push origin ' -NoNewline -ForegroundColor Yellow
        Write-Host $tag -ForegroundColor Yellow
        Read-Host '按回车关闭' | Out-Null
        exit 1
    }
}

Write-Host ('Release 页面：{0}' -f $release.html_url) -ForegroundColor Green

# ---------- 传 jar ----------
$alreadyAsset = $release.assets | Where-Object { $_.name -eq $jar.Name } | Select-Object -First 1
if ($alreadyAsset) {
    Write-Host ('附件 {0} 已经在了，跳过上传。' -f $jar.Name) -ForegroundColor Yellow
    Read-Host '按回车关闭' | Out-Null
    exit 0
}

$curl = 'C:\Windows\System32\curl.exe'
if (-not (Test-Path $curl)) { $curl = 'curl.exe' }

Write-Host ('正在上传 {0}（{1} 字节）……' -f $jar.Name, $jar.Length) -ForegroundColor Yellow
$uploadUrl = "https://uploads.github.com/repos/$slug/releases/$($release.id)/assets?name=$($jar.Name)"
$result = & $curl -sS -X POST -H "Authorization: Bearer $token" -H 'Content-Type: application/octet-stream' --data-binary "@$($jar.FullName)" $uploadUrl
$code = $LASTEXITCODE

Write-Host ''
if ($code -eq 0) {
    Write-Host ('完成：{0}' -f $release.html_url) -ForegroundColor Green
    Write-Host $result -ForegroundColor DarkGray
} else {
    Write-Host '上传失败，响应是：' -ForegroundColor Red
    Write-Host $result -ForegroundColor DarkYellow
    Write-Host '常见原因：token 权限不够（要 repo）、文件太大、网络断了。' -ForegroundColor Yellow
}
Read-Host '按回车关闭' | Out-Null
