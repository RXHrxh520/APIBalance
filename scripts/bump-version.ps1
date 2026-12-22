# 版本号升位工具（Windows PowerShell）
# 同步 versionCode/versionName，并同步所有「当前版本」文档引用。
# 用法：powershell -ExecutionPolicy Bypass -File scripts/bump-version.ps1 [-Type patch|minor|major] [-GradleFile app/build.gradle]
param(
    [ValidateSet('patch', 'minor', 'major')]
    [string]$Type = 'patch',
    [string]$GradleFile = ''
)

$ErrorActionPreference = 'Stop'
$RepoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($GradleFile)) {
    $GradleFile = Join-Path $RepoRoot 'app/build.gradle'
} elseif (-not [System.IO.Path]::IsPathRooted($GradleFile)) {
    $GradleFile = Join-Path (Get-Location) $GradleFile
}
if (-not (Test-Path -LiteralPath $GradleFile)) {
    throw "找不到 $GradleFile，请在仓库根目录执行本脚本"
}

function Read-Text([string]$rel) {
    $p = Join-Path $RepoRoot $rel
    if (-not (Test-Path -LiteralPath $p)) { throw "同步版本号失败：缺少 $rel" }
    return [System.IO.File]::ReadAllText($p)
}

function Write-Text([string]$rel, [string]$text) {
    $p = Join-Path $RepoRoot $rel
    [System.IO.File]::WriteAllText($p, $text, (New-Object System.Text.UTF8Encoding($false)))
}

function Replace-Required([string]$text, [string]$pattern, [string]$replacement, [string]$rel) {
    $updated, $count = [regex]::Replace($text, $pattern, $replacement), 0
    $count = ([regex]::Matches($text, $pattern)).Count
    if ($count -eq 0) { throw "同步版本号失败：$rel 中没有找到 $pattern" }
    return $updated
}

$text = [System.IO.File]::ReadAllText((Resolve-Path $GradleFile))
$mCode = [regex]::Match($text, 'versionCode\s+(\d+)')
$mName = [regex]::Match($text, 'versionName\s+([\x27\"])([^\x27\"]+)\1')
if (-not $mCode.Success -or -not $mName.Success) {
    throw "未能在 $GradleFile 中找到 versionCode / versionName"
}

$oldCode = [int]$mCode.Groups[1].Value
$quote = $mName.Groups[1].Value
$oldName = $mName.Groups[2].Value
$parts = @($oldName.Split('.') | ForEach-Object { if ($_ -match '^\d+$') { [int]$_ } else { 0 } })
while ($parts.Count -lt 3) { $parts += 0 }
switch ($Type) {
    'major' { $parts = @($parts[0] + 1, 0, 0) }
    'minor' { $parts = @($parts[0], $parts[1] + 1, 0) }
    default { $parts = @($parts[0], $parts[1], $parts[2] + 1) }
}
$newCode = $oldCode + 1
$newName = ($parts -join '.')
$nextPatch = (@($parts[0], $parts[1], $parts[2] + 1) -join '.')
$nextMinor = (@($parts[0], $parts[1] + 1, 0) -join '.')
$nextMajor = (@($parts[0] + 1, 0, 0) -join '.')

$text = $text.Substring(0, $mCode.Index) + "versionCode $newCode" + $text.Substring($mCode.Index + $mCode.Length)
$text = $text.Substring(0, $mName.Index) + "versionName $quote$newName$quote" + $text.Substring($mName.Index + $mName.Length)
[System.IO.File]::WriteAllText((Resolve-Path $GradleFile), $text, (New-Object System.Text.UTF8Encoding($false)))

$changed = @()

$doc = Read-Text 'README.md'
$doc = Replace-Required $doc '(源码-v)[0-9]+\.[0-9]+\.[0-9]+' "`${1}$newName" 'README.md'
Write-Text 'README.md' $doc
$changed += 'README.md'

$doc = Read-Text 'docs/release-checklist.md'
$doc = Replace-Required $doc '(versionName` 改成对外版本号，如 `)[0-9]+\.[0-9]+\.[0-9]+(`)' "`${1}$newName`${2}" 'docs/release-checklist.md'
$doc = Replace-Required $doc '(源码-v)[0-9]+\.[0-9]+\.[0-9]+' "`${1}$newName" 'docs/release-checklist.md'
Write-Text 'docs/release-checklist.md' $doc
$changed += 'docs/release-checklist.md'

$today = Get-Date -Format 'yyyy-MM-dd'
$doc = Read-Text 'docs/roadmap.md'
$doc = Replace-Required $doc '(当前源码版本：v)[0-9]+\.[0-9]+\.[0-9]+(（versionCode )\d+(，[^）]*）)' "`${1}$newName`${2}$newCode`${3}" 'docs/roadmap.md'
$doc = [regex]::Replace($doc, '最后更新：\d{4}-\d{2}-\d{2}', "最后更新：$today")
Write-Text 'docs/roadmap.md' $doc
$changed += 'docs/roadmap.md'

$doc = Read-Text 'docs/releases.md'
$doc = Replace-Required $doc '(当前源码版本：v)[0-9]+\.[0-9]+\.[0-9]+(（versionCode )\d+(，[^）]*）)' "`${1}$newName`${2}$newCode`${3}" 'docs/releases.md'
Write-Text 'docs/releases.md' $doc
$changed += 'docs/releases.md'

$doc = Read-Text 'scripts/README.md'
$lines = $doc -split "`n"
$hits = 0
$targets = @{ 'patch' = $nextPatch; 'minor' = $nextMinor; 'major' = $nextMajor }
for ($i = 0; $i -lt $lines.Count; $i++) {
    $m = [regex]::Match($lines[$i], '^(\./scripts/bump-version\.sh (patch|minor|major)\s+# )[0-9]+\.[0-9]+\.[0-9]+( -> )[0-9]+\.[0-9]+\.[0-9]+')
    if ($m.Success) {
        $hits++
        $kind = $m.Groups[2].Value
        $lines[$i] = $m.Groups[1].Value + $newName + $m.Groups[3].Value + $targets[$kind] + $lines[$i].Substring($m.Length)
    }
}
if ($hits -ne 3) { throw "scripts/README.md 中应找到 3 条 bump-version 示例，实际 $hits 条" }
Write-Text 'scripts/README.md' ($lines -join "`n")
$changed += 'scripts/README.md'

$doc = Read-Text '.github/ISSUE_TEMPLATE/bug_report.yml'
$doc = Replace-Required $doc '(例如 v)[0-9]+\.[0-9]+\.[0-9]+' "`${1}$newName" '.github/ISSUE_TEMPLATE/bug_report.yml'
Write-Text '.github/ISSUE_TEMPLATE/bug_report.yml' $doc
$changed += '.github/ISSUE_TEMPLATE/bug_report.yml'

$doc = Read-Text 'CHANGELOG.md'
$m = [regex]::Match($doc, '(?m)^\[未发布\]:\s*(\S+)\s*$')
if (-not $m.Success) { throw 'CHANGELOG.md 中没有找到 [未发布] 链接' }
$oldUrl = $m.Groups[1].Value
$newUrl = [regex]::Replace($oldUrl, '/compare/v[^/]+\.\.\.HEAD$', "/compare/v$newName...HEAD")
if ($newUrl -eq $oldUrl) { throw 'CHANGELOG.md 的 [未发布] 链接不是 compare/vX...HEAD 格式' }
$doc = $doc.Substring(0, $m.Groups[1].Index) + $newUrl + $doc.Substring($m.Groups[1].Index + $m.Groups[1].Length)
$linkLabel = "[$newName]:"
if (-not $doc.Contains($linkLabel)) {
    $newLink = "[$newName]: https://github.com/RXHrxh520/APIBalance/compare/v$oldName...v$newName`n"
    $mm = [regex]::Match($doc, '(?m)^\[未发布\]:.*\r?\n')
    if ($mm.Success) {
        $doc = $doc.Substring(0, $mm.Index + $mm.Length) + $newLink + $doc.Substring($mm.Index + $mm.Length)
    }
}
Write-Text 'CHANGELOG.md' $doc
$changed += 'CHANGELOG.md'

Write-Host "versionCode : $oldCode -> $newCode"
Write-Host "versionName : $oldName -> $newName"
Write-Host ('已同步文档 : ' + ($changed -join ', '))
Write-Host ''
Write-Host '下一步：.\build-release.bat，发布后把 APK 与签名信息发到 Release'
Write-Host '提示：Release 发布满 12 小时仍没有讨论区公告时，release-discussion 工作流会自动补发 Release 正文。'