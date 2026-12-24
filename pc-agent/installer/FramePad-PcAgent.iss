#ifndef MyAppVersion
  #define MyAppVersion "1.0.0"
#endif

[Setup]
AppId={{8E5F2C3D-7B41-4A1E-9C35-3A8B9C10D2F1}
AppName=FramePad PC Agent
AppVersion={#MyAppVersion}
AppVerName=FramePad PC Agent {#MyAppVersion}
AppPublisher=FramePad
DefaultDirName={autopf}\FramePad.PcAgent
DefaultGroupName=FramePad PC Agent
DisableProgramGroupPage=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
PrivilegesRequired=admin
OutputDir=..\dist\win-x64
OutputBaseFilename=FramePad-PcAgent-Setup
SetupIconFile=..\Assets\framepad.ico
UninstallDisplayIcon={app}\FramePad.PcAgent.exe
UninstallDisplayName=FramePad PC Agent
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
CloseApplications=yes
AllowNoIcons=yes

[Languages]
Name: "chinesesimplified"; MessagesFile: "compiler:Languages\ChineseSimplified.isl"

[Tasks]
Name: "autostart"; Description: "开机登录后自动以最高权限静默启动（推荐，用于采集 CPU/GPU 温度）"; GroupDescription: "附加选项:"
Name: "firewall"; Description: "自动放行 Windows 防火墙端口 19800（TCP WebSocket + UDP 局域网发现）"; GroupDescription: "附加选项:"
Name: "desktopicon"; Description: "创建桌面快捷方式"; GroupDescription: "附加选项:"; Flags: unchecked

[Files]
Source: "..\dist\win-x64\FramePad.PcAgent.exe"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\FramePad PC Agent"; Filename: "{app}\FramePad.PcAgent.exe"
Name: "{group}\卸载 FramePad PC Agent"; Filename: "{uninstallexe}"
Name: "{autodesktop}\FramePad PC Agent"; Filename: "{app}\FramePad.PcAgent.exe"; Tasks: desktopicon

[Run]
Filename: "schtasks.exe"; Parameters: "/Run /TN ""FramePadPcAgent"""; Description: "立即启动 FramePad PC Agent"; Tasks: autostart; Flags: runhidden nowait postinstall skipifsilent
Filename: "{app}\FramePad.PcAgent.exe"; Description: "立即启动 FramePad PC Agent"; Tasks: not autostart; Flags: nowait postinstall skipifsilent

[Code]
const
  DotNet8DirectUrl = 'https://aka.ms/dotnet/8.0/windowsdesktop-runtime-win-x64.exe';
  DotNet8DownloadPageUrl = 'https://dotnet.microsoft.com/zh-cn/download/dotnet/8.0';
  TaskName = 'FramePadPcAgent';

var
  DownloadPage: TDownloadWizardPage;

function HasDotNet8DesktopRuntimeInDir(const BaseDir: string): Boolean;
var
  FindRec: TFindRec;
begin
  Result := False;
  if not DirExists(BaseDir) then
    Exit;
  if FindFirst(AddBackslash(BaseDir) + '8.*', FindRec) then
  begin
    try
      repeat
        if (FindRec.Attributes and FILE_ATTRIBUTE_DIRECTORY) <> 0 then
        begin
          Result := True;
          Break;
        end;
      until not FindNext(FindRec);
    finally
      FindClose(FindRec);
    end;
  end;
end;

function HasDotNet8DesktopRuntimeInReg(const RootKey: Integer): Boolean;
var
  Names: TArrayOfString;
  I: Integer;
  RegKey: string;
begin
  Result := False;
  RegKey := 'SOFTWARE\dotnet\Setup\InstalledVersions\x64\sharedfx\Microsoft.WindowsDesktop.App';
  if RegGetValueNames(RootKey, RegKey, Names) then
  begin
    for I := 0 to GetArrayLength(Names) - 1 do
    begin
      if Pos('8.', Names[I]) = 1 then
      begin
        Result := True;
        Exit;
      end;
    end;
  end;
end;

function HasDotNet8DesktopRuntime(): Boolean;
begin
  Result :=
    HasDotNet8DesktopRuntimeInReg(HKLM32) or
    HasDotNet8DesktopRuntimeInReg(HKLM64) or
    HasDotNet8DesktopRuntimeInDir(ExpandConstant('{commonpf64}\dotnet\shared\Microsoft.WindowsDesktop.App'));
end;

procedure InitializeWizard;
begin
  DownloadPage := CreateDownloadPage(
    '正在下载 .NET 8 Desktop Runtime (x64)',
    '请稍候，安装程序正在从微软官方获取运行库安装包...',
    nil
  );
end;

function DownloadAndInstallDotNet8(const SilentInstall: Boolean): Boolean;
var
  InstallerPath: string;
  Args: string;
  ResultCode: Integer;
begin
  Result := False;
  InstallerPath := ExpandConstant('{tmp}\windowsdesktop-runtime-win-x64.exe');

  if SilentInstall then
  begin
    try
      if DownloadTemporaryFile(DotNet8DirectUrl, 'windowsdesktop-runtime-win-x64.exe', '', nil) > 0 then
      begin
        if Exec(InstallerPath, '/install /quiet /norestart', '', SW_HIDE, ewWaitUntilTerminated, ResultCode) then
          Result := HasDotNet8DesktopRuntime();
      end;
    except
      Result := False;
    end;
    Exit;
  end;

  DownloadPage.Clear;
  DownloadPage.Add(DotNet8DirectUrl, 'windowsdesktop-runtime-win-x64.exe', '');
  DownloadPage.Show;
  try
    try
      DownloadPage.Download;
      Args := '/install /passive /norestart';
      if Exec(InstallerPath, Args, '', SW_SHOW, ewWaitUntilTerminated, ResultCode) then
      begin
        Result := HasDotNet8DesktopRuntime();
      end
      else
      begin
        MsgBox('启动 .NET 8 Desktop Runtime 安装程序失败（错误码 ' + IntToStr(ResultCode) + '）。', mbError, MB_OK);
      end;
    except
      MsgBox('下载 .NET 8 Desktop Runtime 失败：' + GetExceptionMessage + #13#10 + '请检查网络，或选择打开微软官网手动下载安装。', mbError, MB_OK);
    end;
  finally
    DownloadPage.Hide;
  end;
end;

function NextButtonClick(CurPageID: Integer): Boolean;
var
  Choice: Integer;
  ErrCode: Integer;
begin
  Result := True;
  if CurPageID = wpReady then
  begin
    while not HasDotNet8DesktopRuntime() do
    begin
      Choice := MsgBox(
        '未检测到 .NET 8 Desktop Runtime (x64)。' + #13#10 +
        'FramePad PC Agent 必须安装 .NET 8 Desktop Runtime (x64) 后才能继续安装和使用。' + #13#10#13#10 +
        '• 点击「是(Y)」：立即下载并安装官方 .NET 8 Desktop Runtime (x64)' + #13#10 +
        '• 点击「否(N)」：打开微软官方下载页自行下载安装' + #13#10 +
        '• 点击「取消」：中止安装',
        mbConfirmation,
        MB_YESNOCANCEL
      );

      if Choice = IDYES then
      begin
        if DownloadAndInstallDotNet8(False) then
        begin
          Break;
        end;
        MsgBox('暂未检测到 .NET 8 Desktop Runtime (x64)，请完成安装后再继续。', mbInformation, MB_OK);
      end
      else if Choice = IDNO then
      begin
        ShellExec('open', DotNet8DownloadPageUrl, '', '', SW_SHOW, ewNoWait, ErrCode);
        MsgBox('请在打开的网页中下载并完成 .NET 8 Desktop Runtime (x64) 安装后，再次点击「安装」继续。', mbInformation, MB_OK);
        Result := False;
        Exit;
      end
      else
      begin
        Result := False;
        Exit;
      end;
    end;
  end;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  Result := '';
  if WizardSilent and (not HasDotNet8DesktopRuntime()) then
  begin
    if not DownloadAndInstallDotNet8(True) then
    begin
      Result := '未检测到 .NET 8 Desktop Runtime (x64)，自动下载安装失败，无法继续静默安装。请手动安装后再试：' + DotNet8DownloadPageUrl;
    end;
  end;
end;

procedure StopExistingAgentAndCleanupLegacyDrivers();
var
  ResultCode: Integer;
begin
  Exec('schtasks.exe', '/End /TN "' + TaskName + '"', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('taskkill.exe', '/F /IM FramePad.PcAgent.exe', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('sc.exe', 'stop WinRing0_1_2_0', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('sc.exe', 'delete WinRing0_1_2_0', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('sc.exe', 'stop LibreHardwareMonitor', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('sc.exe', 'delete LibreHardwareMonitor', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('sc.exe', 'stop R0LibreHardwareMonitor', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('sc.exe', 'delete R0LibreHardwareMonitor', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  DeleteFile(ExpandConstant('{commonappdata}\FramePad.PcAgent\lhm_driver.lock'));
end;

procedure ConfigureFirewallRules();
var
  ResultCode: Integer;
begin
  Exec('netsh.exe', 'advfirewall firewall delete rule name="FramePad PC Agent TCP 19800"', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('netsh.exe', 'advfirewall firewall delete rule name="FramePad PC Agent UDP 19800"', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('netsh.exe', 'advfirewall firewall add rule name="FramePad PC Agent TCP 19800" dir=in action=allow protocol=TCP localport=19800 profile=private,domain', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('netsh.exe', 'advfirewall firewall add rule name="FramePad PC Agent UDP 19800" dir=in action=allow protocol=UDP localport=19800 profile=private,domain', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
end;

procedure RemoveFirewallRules();
var
  ResultCode: Integer;
begin
  Exec('netsh.exe', 'advfirewall firewall delete rule name="FramePad PC Agent TCP 19800"', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('netsh.exe', 'advfirewall firewall delete rule name="FramePad PC Agent UDP 19800"', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
end;

procedure RegisterAutostartScheduledTask();
var
  ResultCode: Integer;
  ExePath: string;
  WorkDir: string;
  PsScript: string;
begin
  ExePath := ExpandConstant('{app}\FramePad.PcAgent.exe');
  WorkDir := ExpandConstant('{app}');
  StringChangeEx(ExePath, '''', '''''', True);
  StringChangeEx(WorkDir, '''', '''''', True);

  PsScript :=
    '$taskUser = ([Security.Principal.WindowsIdentity]::GetCurrent()).Name; ' +
    '$osProd = (Get-CimInstance Win32_OperatingSystem -ErrorAction SilentlyContinue).ProductType; ' +
    '$arg = if ($osProd -and $osProd -ne 1) { ''--safe-mode'' } else { '''' }; ' +
    '$action = if ($arg) { New-ScheduledTaskAction -Execute ''' + ExePath + ''' -Argument $arg -WorkingDirectory ''' + WorkDir + ''' } else { New-ScheduledTaskAction -Execute ''' + ExePath + ''' -WorkingDirectory ''' + WorkDir + ''' }; ' +
    '$trigger = New-ScheduledTaskTrigger -AtLogOn -User $taskUser; ' +
    '$principal = New-ScheduledTaskPrincipal -UserId $taskUser -LogonType Interactive -RunLevel Highest; ' +
    '$settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero) -MultipleInstances IgnoreNew -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1); ' +
    'Register-ScheduledTask -TaskName ''' + TaskName + ''' -Action $action -Trigger $trigger -Principal $principal -Settings $settings -Description ''FramePad Windows PC Hardware Telemetry & Control Agent (:19800)'' -Force | Out-Null';

  if not Exec('powershell.exe', '-NoProfile -ExecutionPolicy Bypass -Command "' + PsScript + '"', '', SW_HIDE, ewWaitUntilTerminated, ResultCode) or (ResultCode <> 0) then
    SuppressibleMsgBox('注册开机自启计划任务失败，可在安装后以管理员运行 install.ps1 修复。', mbInformation, MB_OK, IDOK);
end;

procedure CurStepChanged(CurStep: TSetupStep);
var
  ResultCode: Integer;
begin
  if CurStep = ssInstall then
  begin
    StopExistingAgentAndCleanupLegacyDrivers();
  end
  else if CurStep = ssPostInstall then
  begin
    if WizardIsTaskSelected('firewall') then
      ConfigureFirewallRules();

    if WizardIsTaskSelected('autostart') then
      RegisterAutostartScheduledTask()
    else
      Exec('schtasks.exe', '/Delete /TN "' + TaskName + '" /F', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  end;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  ResultCode: Integer;
begin
  if CurUninstallStep = usUninstall then
  begin
    StopExistingAgentAndCleanupLegacyDrivers();
    Exec('schtasks.exe', '/Delete /TN "' + TaskName + '" /F', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
    RemoveFirewallRules();
  end;
end;
