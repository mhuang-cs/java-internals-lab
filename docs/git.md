# Git 常见场景实战操作手册

> 本手册针对日常开发（尤其是新建仓库、SSH/HTTPS 协议切换、分支冲突等高频痛点）整理，所有命令均可在 IntelliJ IDEA 终端中直接复制或点击左侧运行按钮执行。

---

## 场景一：协议切换（HTTPS 切为 SSH 免密推送）

**适用情况**：本地已有 SSH Key，但新建仓库时误复制了 `https://` 地址，导致 `git push` 报错 `Authentication failed` 或 `403`。

### 1. 查看当前远程仓库地址
```bash
git remote -v
```
*期望输出*：如果显示 `https://github.com/...`，说明需要切换为 SSH 协议。

### 2. 一键切换为 SSH 协议（以当前仓库为例）
```bash
git remote set-url origin git@github.com:mhuang-cs/java-internals-lab.git
```
*(注：如果是其他仓库，将末尾的 `java-internals-lab.git` 替换为对应的仓库名即可)*

### 3. 验证切换结果
```bash
git remote -v
```
*期望输出*：`origin  git@github.com:mhuang-cs/java-internals-lab.git (fetch/push)`

---

## 场景二：新仓库首次推送与冲突解决

**适用情况**：本地代码刚初始化，准备推送到 GitHub 新建的远程仓库。

### 1. 常规首次绑定并推送（远程仓库完全为空时）
```bash
git init
git add .
git commit -m "chore: 初始化项目提交"
git branch -M main
git remote add origin git@github.com:mhuang-cs/你的仓库名.git
git push -u origin main
```

### 2. 解决 `rejected (fetch first)` 历史冲突
**原因**：在 GitHub 网页创建仓库时勾选了 `Add a README file` 或 `.gitignore`，导致远程比本地多了一次初始提交。
```bash
git pull origin main --allow-unrelated-histories
git push -u origin main
```

---

## 场景三：日常高频开发流（拉取、提交、推送）

**适用情况**：日常写完代码后的标准同步流程。

```bash
# 1. 查看当前工作区修改状态
git status

# 2. 暂存所有修改的文件
git add .

# 3. 提交到本地仓库（规范格式：feat/fix/docs/chore）
git commit -m "feat: 完成核心功能开发"

# 4. 拉取远程最新代码（推荐使用 rebase 保持提交历史整洁）
git pull --rebase origin main

# 5. 推送到远程仓库
git push origin main
```

---

## 场景四：紧急撤销与代码暂存（后悔药）

### 1. 临时切换分支修复 Bug，但当前代码还没写完不想提交
```bash
# 将当前未提交的修改压入暂存栈
git stash push -m "临时保存开发进度"

# --- 切去其他分支修完 Bug 回来后 ---

# 恢复之前暂存的代码并删除暂存记录
git stash pop
```

### 2. 代码已经 `git commit` 了，但发现漏改了文件或提交信息写错
```bash
# 先 git add 漏掉的文件，然后执行追加提交（不会产生多余的 commit 记录）
git add .
git commit --amend --no-edit
```

### 3. 彻底放弃本地所有未提交的修改（危险操作，慎用）
```bash
git checkout -- .
git clean -fd
```

---

## 场景五：分支管理（Feature 分支开发模式）

```bash
# 1. 基于当前分支创建并切换到新功能分支
git checkout -b feature/user-service

# 2. 查看所有本地与远程分支
git branch -a

# 3. 切回主分支并合并功能分支
git checkout main
git merge feature/user-service

# 4. 删除已合并的本地功能分支
git branch -d feature/user-service
```