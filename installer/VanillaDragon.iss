#define AppName "Vanilla Dragon"
#define AppVersion "1.0.0"
#define AppPublisher "Aleks O."
#define AppMsi "vanilla-dragon_1.0.0_windows-x64.msi"
#define JavaMsiName "jdk-21.0.12.1_windows-x64_bin.msi"

[Setup]
AppId={{B5B53D03-4C42-4C61-9A73-7E2BB4D7B1F4}
AppName={#AppName}
AppVersion={#AppVersion}
AppPublisher={#AppPublisher}
DefaultDirName={pf}\Vanilla Dragon
PrivilegesRequired=admin
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64
DisableProgramGroupPage=yes
Uninstallable=no
OutputDir=..\build\installer
OutputBaseFilename=vanilla-dragon_1.0.0_windows-x64

[Files]
Source: "..\composeApp\build\compose\binaries\main\msi\{#AppMsi}"; DestDir: "{tmp}"; Flags: deleteafterinstall

[Run]
Filename: "{sys}\msiexec.exe"; Parameters: "/i ""{tmp}\{#AppMsi}"""; \
    StatusMsg: "Installing Vanilla Dragon..."; Flags: waituntilterminated

[Code]
const
  JavaDownloadUrl =
    'https://download.oracle.com/java/21/archive/jdk-21.0.12.1_windows-x64_bin.msi';
  JavaSha256 =
    'e1ddb09dd0af3a78383d5115230a7da1ee7c1055dc0a1c71dec5b33baee86752';
  FfmpegUrl = 'https://ffmpeg.org/download.html';
  ReadmeUrl = 'https://github.com/AleksOBM/vn-music/blob/main/.docs/ffmpeg.md';

var
  ComponentsPage: TWizardPage;
  DownloadPage: TDownloadWizardPage;
  JavaCheckBox: TNewCheckBox;
  JavaStatusLabel: TNewStaticText;
  FfmpegCheckBox: TNewCheckBox;
  FfmpegStatusLabel: TNewStaticText;
  FfmpegInfoLabel: TNewStaticText;
  FfmpegDownloadLink: TNewStaticText;
  FfmpegReadmeLink: TNewStaticText;

function ShowWindow(WindowHandle: Integer; Command: Integer): Boolean;
  external 'ShowWindow@user32.dll stdcall';
function SetForegroundWindow(WindowHandle: Integer): Boolean;
  external 'SetForegroundWindow@user32.dll stdcall';

function JavaHomeFromRegistry(RootKey: Integer): String;
var
  CurrentVersion, JavaHome: String;
  Versions: TArrayOfString;
  I: Integer;
begin
  Result := '';

  if RegQueryStringValue(RootKey, 'SOFTWARE\JavaSoft\JDK\CurrentVersion',
    'CurrentVersion', CurrentVersion) then
  begin
    if RegQueryStringValue(RootKey, 'SOFTWARE\JavaSoft\JDK\' + CurrentVersion,
      'JavaHome', JavaHome) and FileExists(JavaHome + '\bin\java.exe') then
    begin
      if Pos('21', CurrentVersion) = 1 then
        Result := JavaHome;
    end;
  end;

  if Result <> '' then
    Exit;

  if RegGetSubkeyNames(RootKey, 'SOFTWARE\JavaSoft\JDK', Versions) then
    for I := 0 to GetArrayLength(Versions) - 1 do
      if Pos('21', Versions[I]) = 1 then
        if RegQueryStringValue(RootKey, 'SOFTWARE\JavaSoft\JDK\' + Versions[I],
          'JavaHome', JavaHome) and FileExists(JavaHome + '\bin\java.exe') then
        begin
          Result := JavaHome;
          Exit;
        end;
end;

function FindJava21: String;
begin
  Result := JavaHomeFromRegistry(HKLM64);
  if Result = '' then
    Result := JavaHomeFromRegistry(HKLM32);
end;

function JavaIsInstalled: Boolean;
begin
  Result := FindJava21 <> '';
end;

procedure ForceWizardToForeground;
begin
  ShowWindow(WizardForm.Handle, 9);
  SetForegroundWindow(WizardForm.Handle);
  BringToFrontAndRestore;
end;

procedure OpenLink(Sender: TObject);
var
  ErrorCode: Integer;
begin
  if Sender = FfmpegDownloadLink then
    ShellExec('open', FfmpegUrl, '', '', SW_SHOWNORMAL, ewNoWait, ErrorCode)
  else
    ShellExec('open', ReadmeUrl, '', '', SW_SHOWNORMAL, ewNoWait, ErrorCode);
end;

procedure UpdateJavaStatus;
begin
  if JavaIsInstalled then
  begin
    JavaCheckBox.Checked := True;
    JavaCheckBox.Enabled := False;
    JavaStatusLabel.Caption := 'Installed';
    JavaStatusLabel.Font.Color := clGreen;
  end
  else
  begin
    JavaCheckBox.Checked := True;
    JavaCheckBox.Enabled := True;
    JavaStatusLabel.Caption := 'Required for the application';
    JavaStatusLabel.Font.Color := clRed;
  end;
end;

procedure CreateComponentsPage;
begin
  ComponentsPage := CreateCustomPage(wpSelectDir, 'Required components',
    'Select components to install. Java is required to run Vanilla Dragon.');

  JavaCheckBox := TNewCheckBox.Create(ComponentsPage);
  JavaCheckBox.Parent := ComponentsPage.Surface;
  JavaCheckBox.Left := ScaleX(0);
  JavaCheckBox.Top := ScaleY(12);
  JavaCheckBox.Width := ScaleX(260);
  JavaCheckBox.Caption := 'Install Oracle JDK 21 x64';

  JavaStatusLabel := TNewStaticText.Create(ComponentsPage);
  JavaStatusLabel.Parent := ComponentsPage.Surface;
  JavaStatusLabel.Left := ScaleX(275);
  JavaStatusLabel.Top := JavaCheckBox.Top + ScaleY(2);
  JavaStatusLabel.AutoSize := True;

  FfmpegCheckBox := TNewCheckBox.Create(ComponentsPage);
  FfmpegCheckBox.Parent := ComponentsPage.Surface;
  FfmpegCheckBox.Left := ScaleX(0);
  FfmpegCheckBox.Top := ScaleY(48);
  FfmpegCheckBox.Width := ScaleX(260);
  FfmpegCheckBox.Caption := 'Install FFmpeg';
  FfmpegCheckBox.Checked := False;
  FfmpegCheckBox.Enabled := False;

  FfmpegStatusLabel := TNewStaticText.Create(ComponentsPage);
  FfmpegStatusLabel.Parent := ComponentsPage.Surface;
  FfmpegStatusLabel.Left := ScaleX(275);
  FfmpegStatusLabel.Top := FfmpegCheckBox.Top + ScaleY(2);
  FfmpegStatusLabel.Caption := 'Needed for radio recording';
  FfmpegStatusLabel.Font.Color := clGray;

  FfmpegInfoLabel := TNewStaticText.Create(ComponentsPage);
  FfmpegInfoLabel.Parent := ComponentsPage.Surface;
  FfmpegInfoLabel.Left := ScaleX(0);
  FfmpegInfoLabel.Top := ScaleY(82);
  FfmpegInfoLabel.Width := ComponentsPage.SurfaceWidth;
  FfmpegInfoLabel.AutoSize := False;
  FfmpegInfoLabel.Height := ScaleY(42);
  FfmpegInfoLabel.Caption :=
    'FFmpeg installation is not implemented yet.' + #13#10 +
    'You can install it manually using the links below.';

  FfmpegDownloadLink := TNewStaticText.Create(ComponentsPage);
  FfmpegDownloadLink.Parent := ComponentsPage.Surface;
  FfmpegDownloadLink.Left := ScaleX(0);
  FfmpegDownloadLink.Top := ScaleY(135);
  FfmpegDownloadLink.Caption := 'Download FFmpeg';
  FfmpegDownloadLink.Font.Color := clBlue;
  FfmpegDownloadLink.Cursor := crHand;
  FfmpegDownloadLink.OnClick := @OpenLink;

  FfmpegReadmeLink := TNewStaticText.Create(ComponentsPage);
  FfmpegReadmeLink.Parent := ComponentsPage.Surface;
  FfmpegReadmeLink.Left := ScaleX(0);
  FfmpegReadmeLink.Top := ScaleY(160);
  FfmpegReadmeLink.Caption := 'FFmpeg setup instructions';
  FfmpegReadmeLink.Font.Color := clBlue;
  FfmpegReadmeLink.Cursor := crHand;
  FfmpegReadmeLink.OnClick := @OpenLink;

  UpdateJavaStatus;
end;

function DownloadJavaInstaller(FileName: String): Boolean;
var
  DownloadedFileName: String;
begin
  Result := False;
  DownloadPage := CreateDownloadPage('Downloading Java',
    'Downloading Oracle JDK 21...', nil);
  DownloadPage.Add(JavaDownloadUrl, ExtractFileName(FileName), JavaSha256);
  DownloadPage.Show;
  try
    DownloadPage.Download;
    DownloadedFileName := ExpandConstant('{tmp}\') + ExtractFileName(FileName);
    Result := FileExists(DownloadedFileName);
  except
    MsgBox('Oracle JDK could not be downloaded or its checksum is invalid.',
      mbError, MB_OK);
  finally
    DownloadPage.Hide;
    ForceWizardToForeground;
  end;
end;

function InstallJava: Boolean;
var
  JavaMsiPath: String;
  ResultCode: Integer;
begin
  Result := False;
  JavaMsiPath := ExpandConstant('{tmp}\{#JavaMsiName}');

  if not DownloadJavaInstaller(JavaMsiPath) then
    Exit;

  if not Exec(ExpandConstant('{sys}\msiexec.exe'),
    '/i "' + JavaMsiPath + '"', '', SW_SHOWNORMAL, ewWaitUntilTerminated,
    ResultCode) then
    Exit;

  Result := (ResultCode = 0) or (ResultCode = 3010);
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  Result := '';

  if not JavaIsInstalled then
  begin
    if not JavaCheckBox.Checked then
    begin
      Result := 'Oracle JDK 21 is required to run Vanilla Dragon.';
      Exit;
    end;

    if not InstallJava or not JavaIsInstalled then
    begin
      Result := 'Oracle JDK 21 was not installed. Installation was cancelled.';
      Exit;
    end;
  end;
end;

procedure InitializeWizard;
begin
  CreateComponentsPage;
  ForceWizardToForeground;
end;
