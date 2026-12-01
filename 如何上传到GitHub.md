# 怎么把这个包传到 GitHub

## 最快的方式：双击

```
一键上传到GitHub.bat
```

双击后会依次问你：**GitHub 用户名**、**仓库名**（回车默认 `mcphone-pocket-dimension`），然后它自己完成 `git init → add → commit → 建分支 → 关联远端 → push`，最后帮你打开发版页面。

只需要你手动做两件脚本做不了的事：

1. **先在 <https://github.com/new> 建一个空的同名仓库**（什么都别勾）
2. 第一次 push 时在弹出的窗口里**登录 GitHub**（浏览器点授权即可）

担心它乱动？先跑只检查不推送的模式：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\upload-to-github.ps1 -Check
```

---

## 手动方式（想看每一步在干什么就用这个）

这个文件夹**本身就是一个可以推送的仓库**：源码、构建脚本、README、许可、`.gitignore` 都在，直接初始化后推上去就行。

```
src\                 全部 Java 源码与资源（57 个文件）
gradle\              Gradle wrapper 文件
build.gradle         构建脚本（含 AccessTransformer 配置）
settings.gradle      镜像与仓库配置
gradle.properties    版本号、作者、描述、依赖区间
gradlew / gradlew.bat
.gitignore           已经排好 build\、.gradle-home\、依赖 jar
README.md            仓库首页正文
CHANGELOG.md  LICENSE.md
release\             发版用的 jar（不会被提交进仓库，只用来做 Release 附件）
```

---

## 第 1 步：在 GitHub 上建一个空仓库

浏览器打开 <https://github.com/new>：

| 字段 | 填什么 |
|---|---|
| Repository name | `mcphone-pocket-dimension` |
| Description | `A personal pocket dimension App for MCphone.`（随便一句） |
| Visibility | 想公开就 `Public`，只想自己留档就 `Private` |
| Initialize this repository with | **全都不要勾**（README、.gitignore、license 都别勾，本地已经有了，勾了会冲突） |

点 **Create repository**，页面会显示一段命令，先别关。

---

## 第 2 步：确认本机 Git 可用

打开 PowerShell：

```powershell
git --version
```

这台机器上已经装好了（`git version 2.55.0`）。没装的话去 <https://git-scm.com/download/win> 装一个，一路默认即可。

第一次用 Git 的话，先配一下身份（只需一次）：

```powershell
git config --global user.name "你的名字"
git config --global user.email "你的邮箱@example.com"
```

---

## 第 3 步：初始化并推送

```powershell
cd 'C:\Users\123\Desktop\MCphone-Pocket-Dimension-1.0.0-GitHub'

git init
git add .
git commit -m "MCphone: Pocket Dimension 1.0.0"

git branch -M main
git remote add origin https://github.com/<你的账号>/mcphone-pocket-dimension.git
git push -u origin main
```

把 `<你的账号>` 换成实际用户名。推送时会要求登录：

- 弹浏览器窗口 → 点授权即可（Git Credential Manager 会记住）
- 如果是命令行要密码 → **密码那一栏填 Personal Access Token**，不是账号密码。去 <https://github.com/settings/tokens> 生成一个（勾 `repo` 权限），复制后粘进去

推送成功后刷新仓库页，应该能看到源码和 README。

> 如果提示 `remote origin already exists`，说明之前加过，改成：
> `git remote set-url origin https://github.com/<你的账号>/mcphone-pocket-dimension.git`

---

## 第 4 步：发一个 Release，把 jar 挂上去

**方式 A：双击脚本（推荐，省事）**

```
发布Release.bat
```

它用 GitHub API 建 Release（tag `v1.0.0`），把 `release\` 里的 jar 当附件传上去，更新说明直接取 `CHANGELOG.md`。标签已存在就改成更新，附件已存在就跳过，不会传两份。

第一次运行会问你要 **token**：去 <https://github.com/settings/tokens> 生成一个，权限勾 `repo`。粘贴时不会显示内容，脚本只会告诉你收到几位、末四位是什么。

**方式 B：网页手动**

仓库页右侧 → **Releases** → **Draft a new release**：

| 字段 | 填什么 |
|---|---|
| Choose a tag | 输入 `v1.0.0`，点 **Create new tag** |
| Target | `main` |
| Release title | `MCphone: Pocket Dimension 1.0.0` |
| Describe this release | 复制 `CHANGELOG.md` 里 1.0.0 那一节 |

然后在下面的 **Attach binaries** 区域，把 `release\mcphone-pocket-dimension-1.0.0.jar` 拖进去。

点 **Publish release**。这样玩家点进仓库就能直接从 Releases 下载 jar。

---

## 第 5 步：以后改代码再发版

```powershell
cd 'C:\Users\123\Desktop\MCphone-Pocket-Dimension-1.0.0-GitHub'
# 改完代码后
git add .
git commit -m "修了什么"
git push
```

发新版本时：

1. 改 `gradle.properties` 里的 `mod_version`（例如 `1.0.1`）
2. 重新构建（见下）
3. 把新 jar 放进 `release\`，再走一遍第 4 步，tag 用 `v1.0.1`

构建命令（需要 JDK 17）：

```powershell
$env:JAVA_HOME = '<JDK 17 的路径>'
cd '<仓库路径>'
.\gradlew.bat build --no-daemon --console=plain
# 产物 build\libs\mcphone-pocket-dimension-<版本>.jar
```

> 这个项目的本地环境用的是 Gradle 8.8 直接调用（`gradle-8.8\bin\gradle.bat`），因为 wrapper 的官方分发地址在国内会卡死。别人 clone 后若 `gradlew` 卡住，就自己装个 Gradle 8.8 用同样的命令跑。

---

## 注意事项

1. **仓库里没有 MCphone 的 jar**（`.gitignore` 排除了 `libs/*.jar`）。别人想编译，得先自己去 CurseForge 下载 MCphone 1.12.1，放进 `libs\` 目录，`build.gradle` 里的 `compileOnly files("libs/mcphone-...jar")` 才找得到。
2. **`release\` 里的 jar 不会被提交**（`.gitignore` 有 `release/*.jar`），它只是给你做 Release 附件用的。
3. 别把 `build\`、`.gradle-home\` 提交上去——`.gitignore` 已经处理了，`git status` 里看不到它们才对。
4. 仓库公开后，README 里那句 "Forge MDK 模板自带的...已移除" 会显示出来，这是正常的说明。
5. 想让模组页显示主页链接：在 `src\main\resources\META-INF\mods.toml` 里加一行
   `displayURL="https://github.com/<你的账号>/mcphone-pocket-dimension"`，然后重新构建、发版。

---

## 这套脚本踩过的坑（改动前先看）

隔壁上传另一个模组时撞了一晚，下面几条已经在本项目的脚本里处理过，**你自己改脚本时别把处理改回去**：

| 坑 | 症状 | 现在的处理 |
|---|---|---|
| 用户名把 `1` 看成 `i` | `Repository not found` | 弹出来的用户名/仓库名一律复制粘贴，别照截图手打 |
| `$ErrorActionPreference='Stop'` 套 git | 脚本第一屏就崩 | git 会往 stderr 写正常信息；改成 `'Continue'`，自己查 `$LASTEXITCODE` |
| PowerShell 5.1 默认按 ASCII 发请求 | GitHub 回 422、中文变问号 | 请求体显式 `[Text.Encoding]::UTF8.GetBytes($json)` |
| `$_.Exception.Response` 是空的 | 422 看不到原因 | 改用 `$_.ErrorDetails.Message` 读服务器原话 |
| token 明文进截图 | 凭据泄露 | 用 `Read-Host -AsSecureString`，回显只给长度和末四位 |
| `Copy-Item 源 目标` 目标已存在 | 变成 `目标\源\` 嵌套 | 目录对目录用 `robocopy 源 目标 /E` |
| `Set-Content -Encoding UTF8` | 给文件加 BOM，Java 编译报「需要 class」 | 改文本用编辑器；脚本里要写文件用 `[System.IO.File]::WriteAllText` + `UTF8Encoding($false)` |

## 检查清单

推完之后逐条对一遍：

- [ ] 仓库首页显示的是本项目的 README（不是空页面）
- [ ] 仓库里**没有** `build\`、`libs\*.jar`、`release\*.jar`
- [ ] Releases 里有 `v1.0.0`，附件是 `mcphone-pocket-dimension-1.0.0.jar`，能下载
- [ ] 仓库可见性符合预期（Public 才会被别人搜到）
- [ ] 需要的话，`mods.toml` 里补了 `displayURL`
