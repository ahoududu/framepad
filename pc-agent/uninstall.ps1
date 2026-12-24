<#
.SYNOPSIS
FramePad Windows PC Agent 一键卸载脚本
#>
[CmdletBinding()]
param(
    [string]$InstallDir = "$env:ProgramFiles\FramePad.PcAgent",
    [string]$TaskName = "FramePadPcAgent",
    [switch]$Purge
)

$ErrorActionPreference = "Stop"

function Write-Log([string]$Msg) {
    Write-Host "[framepad-pc-uninstall] $Msg"
}

function Test-IsAdmin {
    $id = [Security.Principal.WindowsIdentity]::GetCurrent()
    $p = New-Object Security.Principal.WindowsPrincipal($id)
    return $p.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
}

if (-not (Test-IsAdmin)) {
    throw "请以「管理员身份」运行 PowerShell 后再执行 uninstall.ps1。"
}

if (Get-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue) {
    Stop-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue
    Unregister-ScheduledTask -TaskName $TaskName -Confirm:$false
    Write-Log "已移除计划任务: $TaskName"
}

Get-Process -Name "FramePad.PcAgent" -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Get-CimInstance Win32_Process -Filter "Name='node.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -like "*dev-ws-bridge.js*" } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
Start-Sleep -Milliseconds 500

foreach ($drv in @("WinRing0_1_2_0", "LibreHardwareMonitor", "R0LibreHardwareMonitor")) {
    $svc = Get-Service -Name $drv -ErrorAction SilentlyContinue
    if ($svc) {
        & sc.exe stop $drv 2>$null | Out-Null
        & sc.exe delete $drv 2>$null | Out-Null
        Write-Log "已清理残留内核驱动服务: $drv"
    }
}

foreach ($rule in (Get-NetFirewallRule -DisplayName "FramePad PC Agent*" -ErrorAction SilentlyContinue)) {
    Remove-NetFirewallRule -Name $rule.Name -ErrorAction SilentlyContinue
    Write-Log "已移除防火墙规则: $($rule.DisplayName)"
}

if ($Purge) {
    $progData = Join-Path $env:ProgramData "FramePad.PcAgent"
    if (Test-Path $progData) {
        Remove-Item -Path $progData -Recurse -Force -ErrorAction SilentlyContinue
    }
    if (Test-Path $InstallDir) {
        Remove-Item -Path $InstallDir -Recurse -Force
        Write-Log "已删除安装目录: $InstallDir"
    }
} else {
    Write-Log "卸载完成（保留目录: $InstallDir；如需一并删除请加 -Purge）"
}
