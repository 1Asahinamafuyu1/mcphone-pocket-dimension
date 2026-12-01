#Requires -Version 5.1
<#
    一键把这个文件夹推到 GitHub。

    用法：
        双击同目录的「一键上传到GitHub.bat」
        或者在 PowerShell 里：
            powershell -NoProfile -ExecutionPolicy Bypass -File .\upload-to-github.ps1
            powershell -NoProfile -ExecutionPolicy Bypass -File .\upload-to-github.ps1 -Check   # 只检查不推送
#>
param(
    [switch]$Check
)

# git 会往 stderr 写正常信息（进度、提示），Stop 模式下会被当致命错误，
# 所以这里保持 Continue，靠自己查 $LASTEXITCODE 判断成败。
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

function Line { param($text, $color = 'Gray') Write-Host $text -ForegroundColor $color }
function Head { param($text) Write-Host ''; Write-Host $text -ForegroundColor Cyan }
function Die  { param($text) Write-Host ''; Write-Host $text -ForegroundColor Red; Write-Host ''; Read-Host '按回车关闭' | Out-Null; exit 1 }
function Ask  { param($prompt, $default) if ($default) { Read-Host "$prompt（回车 = $default）" } else { Read-Host $prompt } }

Write-Host '================================================' -ForegroundColor Cyan
Write-Host '  MCphone: Pocket Dimension - 上传到 GitHub'        -ForegroundColor Cyan
Write-Host '================================================' -ForegroundColor Cyan

# ---------- 1. 环境检查 ----------
Head '[1/5] 检查 git'
$git = Get-Command git -ErrorAction SilentlyContinue
if (-not $git) {
    Die '没找到 git。先装 Git for Windows：https://git-scm.com/download/win ，装完重新打开这个脚本。'
}
Line ("git 已就绪：" + (& git --version))

$jar = Join-Path $root 'release\mcphone-pocket-dimension-1.0.0.jar'
if (-not (Test-Path $jar)) {
    Die ("缺少发布文件：" + $jar + "`n先构建，再把 build\libs 里的 jar 放进 release\ 文件夹。")
}
Line ('release 里的 jar 存在：' + (Get-Item $jar).Length + ' 字节')

if ($Check) {
    Head '[Check 模式] 只检查环境，不做任何写操作'
    Line ('工作目录：' + $root)
    Line '正式运行时会执行：'
    Line '  git init / git add . / git commit / git branch -M main'
    Line '  git remote add origin https://github.com/<用户名>/<仓库>.git'
    Line '  git push -u origin main'
    Line '然后打开发布页让你上传 release 里的 jar。'
    Read-Host '按回车关闭' | Out-Null
    exit 0
}

# ---------- 2. 问仓库地址 ----------
Head '[2/5] 填 GitHub 仓库信息'
Line '如果还没建仓库：先在浏览器打开 https://github.com/new ，只填仓库名，什么都别勾。'
Line ''
$user = Ask '你的 GitHub 用户名'
if ([string]::IsNullOrWhiteSpace($user)) { Die '用户名不能为空。' }
$repo = Ask '仓库名' 'mcphone-pocket-dimension'
$user = $user.Trim()
$repo = $repo.Trim()
$url  = "https://github.com/$user/$repo.git"
Line ''
Line ('将推送到：' + $url, 'White')

# ---------- 3. git 身份 ----------
Head '[3/5] 检查提交身份'
$curName  = (& git config user.name)  2>$null
$curEmail = (& git config user.email) 2>$null
if ([string]::IsNullOrWhiteSpace($curName) -or [string]::IsNullOrWhiteSpace($curEmail)) {
    Line '还没配过 git 身份，填一次（只写进本仓库，不动全局设置）：'
    $n = Ask '署名'
    $e = Ask '邮箱'
    if ([string]::IsNullOrWhiteSpace($n) -or [string]::IsNullOrWhiteSpace($e)) { Die '署名和邮箱都要填。' }
    & git config user.name  $n
    & git config user.email $e
    Line '已写入本仓库配置。'
} else {
    Line ("身份：" + $curName + ' <' + $curEmail + '>')
}

if ($Check) {
    Head '[Check 模式] 只检查，不执行任何写操作'
    Line ("会执行：git init / add / commit / branch -M main / remote origin -> " + $url + " / push -u origin main")
    Line ('工作目录：' + $root)
    $pending = (& git status --porcelain) 2>$null
    if ($pending) {
        Line ('待提交改动：' + (($pending | Measure-Object).Count) + ' 个文件')
    } else {
        Line '当前没有待提交改动（或者还不是 git 仓库，属正常）。'
    }
    Read-Host '按回车关闭' | Out-Null
    exit 0
}

# ---------- 4. 提交 ----------
Head '[4/5] 创建本地提交'
if (-not (Test-Path (Join-Path $root '.git'))) {
    & git init | Out-Null
    Line 'git init 完成。'
} else {
    Line '已经是 git 仓库，跳过 init。'
}

& git add . 2>&1 | Out-Null
$pending = & git status --porcelain
if ($pending) {
    $count = ($pending | Measure-Object).Count
    & git commit -m 'MCphone: Pocket Dimension 1.0.0' 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { Die 'git commit 失败，看上面 git 的报错。' }
    Line ("已提交 " + $count + " 个改动。")
} else {
    Line '没有需要提交的改动。'
}
& git branch -M main 2>&1 | Out-Null

# ---------- 5. 关联并推送 ----------
Head '[5/5] 关联远端并推送'
$remotes = & git remote
if ($remotes -contains 'origin') {
    & git remote set-url origin $url
    Line '已更新 origin 地址。'
} else {
    & git remote add origin $url
    Line '已添加 origin。'
}

Line '正在推送……第一次会弹窗让你登录 GitHub（浏览器点授权即可）。'
& git push -u origin main
if ($LASTEXITCODE -ne 0) {
    Write-Host ''
    Line '推送没成功。常见原因：' 'Yellow'
    Line '  - 仓库还没在 GitHub 上创建 → 去 https://github.com/new 建一个同名空仓库' 'Yellow'
    Line '  - 账号密码不对 → 提示要密码时填 Personal Access Token（https://github.com/settings/tokens ，勾 repo）' 'Yellow'
    Line '  - 仓库名或用户名拼错 → 看上面的推送地址对不对' 'Yellow'
    Read-Host '按回车关闭' | Out-Null
    exit 1
}

Line ''
Line '推送成功！' 'Green'
Line ('仓库地址：https://github.com/' + $user + '/' + $repo)
Line ''
Line '最后一步：发 Release 把 jar 挂上去（浏览器会帮你打开页面）：'
Line '  1) Tag 选 v1.0.0'
Line '  2) 标题填 MCphone: Pocket Dimension 1.0.0'
Line '  3) 说明框粘贴 CHANGELOG.md 里 1.0.0 那段'
Line '  4) 把 release\mcphone-pocket-dimension-1.0.0.jar 拖进附件区'
Line '  5) 点 Publish release'
Write-Host ''
$open = Read-Host '现在打开发版页面？(Y/n)'
if ($open -ne 'n' -and $open -ne 'N') {
    Start-Process ("https://github.com/" + $user + "/" + $repo + "/releases/new?tag=v1.0.0")
}
Read-Host '按回车关闭' | Out-Null
