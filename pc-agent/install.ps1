<#
.SYNOPSIS
FramePad Windows PC Agent 一键安装 / 升级脚本

.DESCRIPTION
支持两种模式：
1. Auto / DotNet（默认）：优先发布或使用已编译的 FramePad.PcAgent.exe（完整硬件监控 + 媒体控制 + ADB 反向代理）
2. NodeBridge：使用 dev-ws-bridge.js + node.exe 注册后台自启（无需 .NET SDK，仅基础指标与控制）

用法（管理员 PowerShell）：
  Set-ExecutionPolicy -Scope Process Bypass
  .\install.ps1
  .\install.ps1 -Mode NodeBridge
  .\install.ps1 -SelfContained:$false
#>
[CmdletBinding()]
param(
    [ValidateSet("Auto", "DotNet", "NodeBridge")]
    [string]$Mode = "Auto",
    [string]$InstallDir = "$env:ProgramFiles\FramePad.PcAgent",
    [string]$TaskName = "FramePadPcAgent",
    [string]$SourceExe = "",
    [bool]$SelfContained = $true,
    [switch]$SafeMode,
    [switch]$SkipFirewall,
    [switch]$NoStart
)

$ErrorActionPreference = "Stop"

function Write-Log([string]$Msg) {
    Write-Host "[framepad-pc-install] $Msg"
}

function Test-IsAdmin {
    $id = [Security.Principal.WindowsIdentity]::GetCurrent()
    $p = New-Object Security.Principal.WindowsPrincipal($id)
    return $p.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
}

if (-not (Test-IsAdmin)) {
    throw "请以「管理员身份」运行 PowerShell 后再执行 install.ps1（需要配置防火墙端口 19800 及高权限计划任务）。"
}

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$CsprojPath = Join-Path $ScriptDir "FramePad.PcAgent.csproj"
$BridgePath = Join-Path $ScriptDir "dev-ws-bridge.js"
$Port = 19800

function Find-DotNet8Sdk {
    $cmd = Get-Command dotnet -ErrorAction SilentlyContinue
    if (-not $cmd) { return $false }
    $sdks = & dotnet --list-sdks 2>$null
    return [bool]($sdks | Where-Object { $_ -match '^8\.' })
}

function Find-PrebuiltExe {
    $candidates = @()
    if ($SourceExe) { $candidates += $SourceExe }
    $candidates += @(
        (Join-Path $ScriptDir "FramePad.PcAgent.exe"),
        (Join-Path $ScriptDir "dist\win-x64\FramePad.PcAgent.exe"),
        (Join-Path $ScriptDir "dist\win-x64-slim\FramePad.PcAgent.exe"),
        (Join-Path $ScriptDir "bin\Release\net8.0-windows\win-x64\publish\FramePad.PcAgent.exe"),
        (Join-Path $ScriptDir "bin\Release\net8.0-windows\FramePad.PcAgent.exe")
    )
    foreach ($c in $candidates) {
        if ($c -and (Test-Path $c -PathType Leaf)) {
            return (Resolve-Path $c).Path
        }
    }
    return $null
}

# 1. 决定运行模式
$hasSdk = Find-DotNet8Sdk
$prebuiltExe = Find-PrebuiltExe
$nodeCmd = Get-Command node -ErrorAction SilentlyContinue

$selectedMode = $Mode
if ($selectedMode -eq "Auto") {
    if ($prebuiltExe -or $hasSdk) {
        $selectedMode = "DotNet"
    } elseif ($nodeCmd -and (Test-Path $BridgePath)) {
        Write-Log "未检测到 .NET 8 SDK 及预编译 EXE，自动回退到 NodeBridge 模式（基础指标）。"
        $selectedMode = "NodeBridge"
    } else {
        throw "未找到 .NET 8 SDK、预编译 FramePad.PcAgent.exe 或 Node.js。请先安装 .NET 8 SDK（winget install Microsoft.DotNet.SDK.8）后重试。"
    }
}

Write-Log "安装模式: $selectedMode | 目标目录: $InstallDir"

# 2. 停止已有任务与进程
$existingTask = Get-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue
if ($existingTask) {
    Write-Log "停止已存在的计划任务: $TaskName"
    Stop-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue
}
Get-Process -Name "FramePad.PcAgent" -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Get-CimInstance Win32_Process -Filter "Name='node.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -like "*dev-ws-bridge.js*" } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
Start-Sleep -Milliseconds 500

# 清理可能由旧版本 LibreHardwareMonitor/WinRing0 残留的内核驱动服务，防止 Server/HVCI 环境重启蓝屏
foreach ($drv in @("WinRing0_1_2_0", "LibreHardwareMonitor", "R0LibreHardwareMonitor")) {
    $svc = Get-Service -Name $drv -ErrorAction SilentlyContinue
    if ($svc) {
        Write-Log "清理旧版硬件驱动服务: $drv"
        & sc.exe stop $drv 2>$null | Out-Null
        & sc.exe delete $drv 2>$null | Out-Null
    }
}

New-Item -ItemType Directory -Force -Path $InstallDir | Out-Null

# 3. 准备可执行文件
$taskExecute = ""
$taskArgs = ""

if ($selectedMode -eq "DotNet") {
    if ($SourceExe -and $prebuiltExe) {
        $srcDir = Split-Path -Parent $prebuiltExe
        Write-Log "复制指定预编译产物: $srcDir -> $InstallDir"
        Copy-Item -Path (Join-Path $srcDir "*") -Destination $InstallDir -Recurse -Force
    } elseif ($hasSdk -and (Test-Path $CsprojPath)) {
        $scFlag = if ($SelfContained) { "true" } else { "false" }
        Write-Log "检测到 .NET 8 SDK，正在编译发布 (SelfContained=$scFlag)..."
        $publishOut = Join-Path $ScriptDir "dist\win-x64"
        $nugetList = (& dotnet nuget list source 2>$null | Out-String)
        $publishArgs = @(
            "publish", $CsprojPath,
            "-c", "Release",
            "-r", "win-x64",
            "--self-contained", $scFlag,
            "-p:PublishSingleFile=true",
            "-p:IncludeNativeLibrariesForSelfExtract=true",
            "-o", $publishOut
        )
        if ($nugetList -notmatch 'https?://') {
            $publishArgs += @("--source", "https://api.nuget.org/v3/index.json")
        }
        & dotnet @publishArgs
        if ($LASTEXITCODE -ne 0) {
            throw "dotnet publish 失败（退出码 $LASTEXITCODE）。"
        }
        Copy-Item -Path (Join-Path $publishOut "*") -Destination $InstallDir -Recurse -Force
    } elseif ($prebuiltExe) {
        $srcDir = Split-Path -Parent $prebuiltExe
        Write-Log "复制预编译产物: $srcDir -> $InstallDir"
        Copy-Item -Path (Join-Path $srcDir "*") -Destination $InstallDir -Recurse -Force
    } else {
        throw "DotNet 模式需要 .NET 8 SDK（用于编译）或通过 -SourceExe 指定已编译的 FramePad.PcAgent.exe。"
    }

    $targetExe = Join-Path $InstallDir "FramePad.PcAgent.exe"
    if (-not (Test-Path $targetExe)) {
        throw "安装失败：未在 $InstallDir 找到 FramePad.PcAgent.exe"
    }
    $taskExecute = $targetExe
    $osProdType = (Get-CimInstance Win32_OperatingSystem -ErrorAction SilentlyContinue).ProductType
    if ($SafeMode -or ($osProdType -and $osProdType -ne 1)) {
        $taskArgs = "--safe-mode"
        Write-Log "已启用无驱动安全模式 (--safe-mode)，避免 Windows Server / D3DKMT 蓝屏。"
    }
} else {
    if (-not $nodeCmd) {
        throw "NodeBridge 模式需要安装 Node.js。"
    }
    if (-not (Test-Path $BridgePath)) {
        throw "未找到 $BridgePath"
    }
    $targetJs = Join-Path $InstallDir "dev-ws-bridge.js"
    Copy-Item -Path $BridgePath -Destination $targetJs -Force

    # 用 wscript.exe + vbs 启动可避免登录后弹出 cmd 黑框
    $vbsPath = Join-Path $InstallDir "run-bridge-hidden.vbs"
    $nodeExeEsc = $nodeCmd.Source.Replace('"', '""')
    $jsEsc = $targetJs.Replace('"', '""')
    $vbsBody = @"
Set shell = CreateObject("WScript.Shell")
shell.Run """$nodeExeEsc"" ""$jsEsc""", 0, False
"@
    Set-Content -Path $vbsPath -Value $vbsBody -Encoding ASCII
    $taskExecute = "wscript.exe"
    $taskArgs = "`"$vbsPath`""
}

# 4. 配置 Windows 防火墙（TCP/UDP 19800）
if (-not $SkipFirewall) {
    $rules = @(
        @{ Name = "FramePad PC Agent TCP $Port"; Proto = "TCP" },
        @{ Name = "FramePad PC Agent UDP $Port"; Proto = "UDP" }
    )
    foreach ($r in $rules) {
        $old = Get-NetFirewallRule -DisplayName $r.Name -ErrorAction SilentlyContinue
        if ($old) {
            Remove-NetFirewallRule -DisplayName $r.Name -ErrorAction SilentlyContinue
        }
        New-NetFirewallRule `
            -DisplayName $r.Name `
            -Direction Inbound `
            -Protocol $r.Proto `
            -LocalPort $Port `
            -Action Allow `
            -Profile Private,Domain,Public | Out-Null
        Write-Log "已放行防火墙规则: $($r.Name)"
    }
}

# 5. 注册高权限开机自启计划任务（读取 CPU/GPU 温度传感器需要最高权限）
$action = if ($taskArgs) {
    New-ScheduledTaskAction -Execute $taskExecute -Argument $taskArgs -WorkingDirectory $InstallDir
} else {
    New-ScheduledTaskAction -Execute $taskExecute -WorkingDirectory $InstallDir
}
$trigger = New-ScheduledTaskTrigger -AtLogOn -User $env:USERNAME
$principal = New-ScheduledTaskPrincipal -UserId $env:USERNAME -LogonType Interactive -RunLevel Highest
$settings = New-ScheduledTaskSettingsSet `
    -AllowStartIfOnBatteries `
    -DontStopIfGoingOnBatteries `
    -ExecutionTimeLimit ([TimeSpan]::Zero) `
    -MultipleInstances IgnoreNew `
    -RestartCount 3 `
    -RestartInterval (New-TimeSpan -Minutes 1)

Register-ScheduledTask `
    -TaskName $TaskName `
    -Action $action `
    -Trigger $trigger `
    -Principal $principal `
    -Settings $settings `
    -Description "FramePad Windows PC Hardware Telemetry & Control Agent (:$Port)" `
    -Force | Out-Null
Write-Log "已注册计划任务: $TaskName（用户登录后自动以最高权限启动）"

# 6. 立即启动并探活
if (-not $NoStart) {
    Start-ScheduledTask -TaskName $TaskName
    $listening = $false
    for ($i = 0; $i -lt 20; $i++) {
        Start-Sleep -Milliseconds 500
        $conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
        if ($conn) {
            $listening = $true
            break
        }
    }
    if ($listening) {
        Write-Log "端口 :$Port 监听正常！"
    } else {
        Write-Warning "计划任务已启动，但暂未检测到端口 :$Port 监听，请检查任务状态：Get-ScheduledTaskInfo -TaskName $TaskName"
    }
}

$localIps = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" } |
    Select-Object -ExpandProperty IPAddress

Write-Host ""
Write-Host "=========================================="
Write-Host " FramePad PC Agent 部署完成"
Write-Host " 运行模式 : $selectedMode"
Write-Host " 安装目录 : $InstallDir"
Write-Host " 计划任务 : $TaskName"
Write-Host " 监听端口 : $Port (WebSocket TCP + Discovery UDP)"
if ($localIps) {
    Write-Host " 本机 IP  : $($localIps -join ', ')"
}
Write-Host " 有线兜底 : 平板 USB 连接时填入 127.0.0.1:$Port"
Write-Host "=========================================="
