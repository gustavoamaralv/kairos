@echo off
setlocal
cd /d "%~dp0"

if /I "%~1"=="smtp" goto :config_smtp
if /I "%~1"=="config-smtp" goto :config_smtp
if /I "%~1"=="ensaio" goto :rehearse_update
if /I "%~1"=="resolver-pid" goto :resolve_pid
if /I "%~1"=="atualizar" goto :apply_update

if not exist "%~dp0data\kairos-local\kairos.cmd" (
    echo Inicializador local nao encontrado em data\kairos-local\kairos.cmd.
    echo Consulte o README.md e docs\SECURITY_OPERATIONS.md para preparar o ambiente local.
    exit /b 1
)

if not defined KAIROS_MAIL_PASSWORD if exist "%~dp0private\mail-password.dpapi" (
    for /f "usebackq delims=" %%P in (`powershell -NoProfile -NonInteractive -Command "$s = Get-Content -LiteralPath '%~dp0private\mail-password.dpapi' -Raw; $sec = ConvertTo-SecureString ($s.Trim()); $b = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec); try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($b) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b) }"`) do set "KAIROS_MAIL_PASSWORD=%%P"
)

call "%~dp0data\kairos-local\kairos.cmd" %*
exit /b %ERRORLEVEL%

:config_smtp
if exist "%~dp0target\kr018\private\Configurar-SMTP-KR018.ps1" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0target\kr018\private\Configurar-SMTP-KR018.ps1"
    exit /b %ERRORLEVEL%
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $dir=Join-Path '%~dp0' 'private'; New-Item -ItemType Directory -Path $dir -Force | Out-Null; $acl=Get-Acl -LiteralPath $dir; $acl.SetAccessRuleProtection($true,$false); foreach($id in @([Security.Principal.WindowsIdentity]::GetCurrent().User,[Security.Principal.SecurityIdentifier]::new('S-1-5-18'),[Security.Principal.SecurityIdentifier]::new('S-1-5-32-544'))){ $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($id,'FullControl','ContainerInherit,ObjectInherit','None','Allow')) }; Set-Acl -LiteralPath $dir -AclObject $acl; $h=(Read-Host 'Servidor SMTP [smtp.gmail.com]').Trim(); if(!$h){$h='smtp.gmail.com'}; $p=(Read-Host 'Porta SMTP [587]').Trim(); if(!$p){$p='587'}; $u=(Read-Host 'E-mail/usuario SMTP').Trim(); if(!$u){throw 'Informe o usuario SMTP.'}; $f=(Read-Host \"Remetente From [$u]\").Trim(); if(!$f){$f=$u}; $ssl=if($p -eq '465'){'true'}else{'false'}; $tls=if($ssl -eq 'true'){'false'}else{'true'}; $sec=Read-Host 'Senha de app SMTP (oculta)' -AsSecureString; if($sec.Length -eq 0){throw 'A senha nao pode ser vazia.'}; $sec | ConvertFrom-SecureString | Set-Content -LiteralPath (Join-Path $dir 'mail-password.dpapi') -Encoding ASCII -NoNewline; @(\"kairos.mail.host=$h\",\"kairos.mail.port=$p\",\"kairos.mail.username=$u\",\"kairos.mail.from=$f\",\"kairos.mail.smtp.auth=true\",\"kairos.mail.smtp.starttls=$tls\",\"kairos.mail.smtp.ssl=$ssl\") | Set-Content -LiteralPath (Join-Path $dir 'mail.properties') -Encoding UTF8; Write-Host 'SMTP privado configurado em private\mail.properties e private\mail-password.dpapi (DPAPI + ACL restrita).'"
exit /b %ERRORLEVEL%

:rehearse_update
if exist "%~dp0target\kr0191\private\Ensaio-KR0191.ps1" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0target\kr0191\private\Ensaio-KR0191.ps1"
    exit /b %ERRORLEVEL%
)
if not exist "%~dp0target\kr018\private\Ensaio-KR018.ps1" (
    echo Roteiro de ensaio nao encontrado em target\kr0191\private\Ensaio-KR0191.ps1.
    exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0target\kr018\private\Ensaio-KR018.ps1"
exit /b %ERRORLEVEL%

:resolve_pid
if exist "%~dp0target\kr0191\private\Ensaio-KR0191.ps1" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0target\kr0191\private\Ensaio-KR0191.ps1" -ResolverPidResidual
    exit /b %ERRORLEVEL%
)
if not exist "%~dp0target\kr018\private\Ensaio-KR018.ps1" (
    echo Roteiro de ensaio nao encontrado em target\kr0191\private\Ensaio-KR0191.ps1.
    exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0target\kr018\private\Ensaio-KR018.ps1" -ResolverPidResidual
exit /b %ERRORLEVEL%

:apply_update
shift
if exist "%~dp0target\kr0191\private\Atualizar-KR0191.ps1" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0target\kr0191\private\Atualizar-KR0191.ps1" %1 %2 %3
    exit /b %ERRORLEVEL%
)
if not exist "%~dp0target\kr018\private\Atualizar-KR018.ps1" (
    echo Roteiro de atualizacao nao encontrado em target\kr0191\private\Atualizar-KR0191.ps1.
    exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0target\kr018\private\Atualizar-KR018.ps1" %1 %2 %3
exit /b %ERRORLEVEL%
