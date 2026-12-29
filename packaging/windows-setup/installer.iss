; Run ./gradlew build in the main folder first, then build.sh here, which passes the version.
#define MyAppName "Kobyte Launcher"
#define MyAppId "KobyteLauncher"
#define MyAppURL "https://github.com/Master3307/KobyteLauncher"

[Setup]
AppId={{7D2F06AB-1BFF-4348-AEE3-E7027CB84491}
AppName={#MyAppName}
AppVerName={#MyAppName}
AppPublisher=Korbinian Hirmer
AppVersion={#MyAppVersion}
VersionInfoVersion={#MyAppVersion}
AppPublisherURL={#MyAppURL}
AppSupportURL={#MyAppURL}
AppUpdatesURL={#MyAppURL}
AlwaysShowComponentsList=no
DefaultDirName={userappdata}\{#MyAppId}
DisableDirPage=auto
DisableWelcomePage=no
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
LicenseFile=..\..\LICENSE
PrivilegesRequired=lowest
; the bundled Java is 64 bit
ArchitecturesAllowed=x64compatible
SetupIconFile=..\..\src\main\resources\assets\image\icon.ico
WizardImageFile=wizardimage.bmp
Compression=lzma
SolidCompression=yes
OutputBaseFilename={#MyAppId}-setup-{#MyAppVersion}
UninstallDisplayIcon={app}\{#MyAppId}.exe
UninstallDisplayName={#MyAppName} Setup
WizardStyle=modern
ChangesAssociations=yes

[Run]
Filename: {tmp}\7za.exe; Parameters: "x ""{tmp}\jre.zip"" -o""{app}\"" * -r -aoa"; Flags: runhidden runascurrentuser; Check: HasJre
Filename: {app}\{#MyAppId}.exe; Description: {cm:LaunchProgram,{#MyAppName}}; Flags: nowait postinstall skipifsilent

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: checkedonce

[Files]
Source: "7za.exe"; DestDir: "{tmp}"; Flags: deleteafterinstall
Source: "..\..\dist\{#MyAppId}-{#MyAppVersion}.exe"; DestDir: "{app}"; DestName: "{#MyAppId}.exe"; Flags: ignoreversion
Source: "{tmp}\jre.zip"; DestDir: "{tmp}"; Flags: external deleteafterinstall; Check: HasJre

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppId}.exe"
Name: "{userdesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppId}.exe"; Tasks: desktopicon
Name: "{group}\{cm:UninstallProgram,{#MyAppName}}"; Filename: "{uninstallexe}"

[InstallDelete]
Type: filesandordirs; Name: "{app}\jre"

[UninstallDelete]
Type: filesandordirs; Name: "{app}\jre"

[Code]
const
  // when you change the version, also change the hash and the folder inside the zip
  // the same version as bundledJre in config.json, or the launcher replaces it at the first start
  JREURL = 'https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2/OpenJDK17U-jre_x64_windows_hotspot_17.0.21.1_2.zip';
  JREHASH = '739d8f2fd286dc2736d55cc8c9260980baefd275ad48cda242335bb0f08e0795';
  JREFOLDER = 'jdk-17.0.21.1+2-jre';

var
  DownloadPage: TDownloadWizardPage;
  JreDownloaded: Boolean;

function HasJre: Boolean;
begin
  Result := JreDownloaded;
end;

procedure InitializeWizard;
begin
  DownloadPage := CreateDownloadPage(SetupMessage(msgWizardPreparing), SetupMessage(msgPreparingDesc), nil);
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
  if (CurStep = ssPostInstall) and JreDownloaded then begin
    if not RenameFile(ExpandConstant('{app}') + '\' + JREFOLDER, ExpandConstant('{app}\jre')) then begin
      MsgBox('Failed to rename jre directory. Please try again', mbError, MB_OK);
      WizardForm.Close;
    end
  end
end;

function NextButtonClick(CurPageID: Integer): Boolean;
var
  Retry: Boolean;
  Answer: Integer;
begin
  if CurPageID = wpReady then begin
    try
      // Java is optional: without it, the launcher uses the Java that is installed
      repeat
        DownloadPage.Clear;
        DownloadPage.Add(JREURL, 'jre.zip', JREHASH);
        DownloadPage.Show;
        try
          DownloadPage.Download;
          JreDownloaded := True;
          Result := True;
          Retry := False;
        except
          Answer := SuppressibleMsgBox(AddPeriod(GetExceptionMessage), mbCriticalError, MB_ABORTRETRYIGNORE, IDIGNORE);
          Retry := (Answer = IDRETRY);
          Result := (Answer <> IDABORT);
        end;
      until not Retry;
    finally
      DownloadPage.Hide;
    end;
  end else
    Result := True;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
begin
  if CurUninstallStep = usPostUninstall then
  begin
    // package managers uninstall without questions, and then the data has to stay
    if SuppressibleMsgBox('Do you want to delete all of the launcher''s data (instances, downloads, saves, etc)?', mbConfirmation, MB_YESNO, IDNO) = IDYES then begin
        if DelTree(ExpandConstant('{app}/'), True, True, True) then
        begin
        end else
        begin
            MsgBox('Error deleting user data. Please delete it manually.', mbError, MB_OK);
        end;
    end;
  end;
end;
