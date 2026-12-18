[CmdletBinding()]
param(
    [string]$Version = "1.0.0",
    [switch]$SelfContained
)

$ErrorActionPreference = "Stop"

$InstallerDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$PcAgentDir = Split-Path -Parent $InstallerDir
$CsprojPath = Join-Path $PcAgentDir "FramePad.PcAgent.csproj"
$DistDir = Join-Path $PcAgentDir "dist\win-x64"
$IssPath = Join-Path $InstallerDir "FramePad-PcAgent.iss"

# 1. 发布轻量单文件 FramePad.PcAgent.exe
$scFlag = if ($SelfContained) { "true" } else { "false" }
Write-Host "[framepad-installer] 正在发布 FramePad.PcAgent.exe (SelfContained=$scFlag)..."
if (Test-Path $DistDir) {
    Get-ChildItem -Path $DistDir -Filter "*.pdb" -File -ErrorAction SilentlyContinue | Remove-Item -Force -ErrorAction SilentlyContinue
}

$nugetList = (& dotnet nuget list source 2>$null | Out-String)
$publishArgs = @(
    "publish", $CsprojPath,
    "-c", "Release",
    "-r", "win-x64",
    "--self-contained", $scFlag,
    "-p:PublishSingleFile=true",
    "-p:IncludeNativeLibrariesForSelfExtract=true",
    "-o", $DistDir
)
if ($nugetList -notmatch 'https?://') {
    $publishArgs += @("--source", "https://api.nuget.org/v3/index.json")
}
& dotnet @publishArgs
if ($LASTEXITCODE -ne 0) {
    throw "dotnet publish 失败（退出码 $LASTEXITCODE）。"
}

# 2. 查找或自动获取 Inno Setup (ISCC.exe)
function Find-Iscc {
    $candidates = @(
        (Join-Path $InstallerDir ".tools\Tools.InnoSetup\tools\ISCC.exe"),
        "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
        "${env:ProgramFiles}\Inno Setup 6\ISCC.exe",
        "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe",
        "${env:ProgramFiles}\Inno Setup 7\ISCC.exe",
        "$env:LOCALAPPDATA\Programs\Inno Setup 7\ISCC.exe"
    )
    foreach ($c in $candidates) {
        if ($c -and (Test-Path $c -PathType Leaf)) {
            return $c
        }
    }
    $cmd = Get-Command ISCC.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

$iscc = Find-Iscc
if (-not $iscc) {
    Write-Host "[framepad-installer] 未检测到本地 Inno Setup，正在从 NuGet 获取 Tools.InnoSetup..."
    $toolRoot = Join-Path $InstallerDir ".tools\Tools.InnoSetup"
    New-Item -ItemType Directory -Force -Path $toolRoot | Out-Null
    $nupkg = Join-Path $env:TEMP "tools.innosetup.7.1.1.zip"
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -Uri "https://api.nuget.org/v3-flatcontainer/tools.innosetup/7.1.1/tools.innosetup.7.1.1.nupkg" -OutFile $nupkg -UseBasicParsing
    Expand-Archive -Path $nupkg -DestinationPath $toolRoot -Force
    Remove-Item $nupkg -Force -ErrorAction SilentlyContinue
    $iscc = Find-Iscc
}

if (-not $iscc) {
    throw "未找到 ISCC.exe，无法构建安装包。"
}

# 3. 编译 FramePad-PcAgent-Setup.exe
$cleanVer = ($Version -replace '^v', '') -replace '[^0-9\.].*$', ''
if (-not $cleanVer) { $cleanVer = "1.0.0" }

Write-Host "[framepad-installer] 正在使用 $iscc 编译安装包 (v$cleanVer)..."
& $iscc "/DMyAppVersion=$cleanVer" $IssPath
if ($LASTEXITCODE -ne 0) {
    throw "ISCC 编译失败（退出码 $LASTEXITCODE）。"
}

$setupExe = Join-Path $DistDir "FramePad-PcAgent-Setup.exe"
$setupInfo = Get-Item $setupExe
Write-Host "[framepad-installer] 构建完成: $($setupInfo.FullName) ($([math]::Round($setupInfo.Length / 1MB, 2)) MB)"
