[CmdletBinding()]
param(
    [string]$DeviceSerial,
    [string]$Sdk = 'F:\Android\Sdk',
    [string]$Keystore = 'F:\Android\KeyStore\key2026.4.10',
    [string]$KeyAlias = 'key2026.4.10',
    [switch]$RefreshCredential,
    [switch]$CacheOnly,
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Security
$project = Split-Path -Parent $PSScriptRoot
$credentialDirectory = Join-Path $env:LOCALAPPDATA 'FAwoo\Signing'
$credentialPath = Join-Path $credentialDirectory 'release.dpapi'

function Read-SigningCredential {
    Add-Type -AssemblyName System.Windows.Forms
    $form = New-Object Windows.Forms.Form
    $form.Text = 'FAwoo Release 签名'
    $form.ClientSize = [Drawing.Size]::new(380, 185)
    $form.StartPosition = 'CenterScreen'
    $form.FormBorderStyle = 'FixedDialog'
    $form.TopMost = $true
    $form.MinimizeBox = $false
    $form.MaximizeBox = $false
    $fields = @()
    foreach ($label in @('密钥库口令', '私钥口令（相同则留空）')) {
        $caption = New-Object Windows.Forms.Label
        $caption.Text = $label
        $caption.AutoSize = $true
        $caption.Location = [Drawing.Point]::new(16, 12 + $fields.Count * 64)
        $field = New-Object Windows.Forms.TextBox
        $field.UseSystemPasswordChar = $true
        $field.Location = [Drawing.Point]::new(16, 36 + $fields.Count * 64)
        $field.Width = 348
        $form.Controls.AddRange(@($caption, $field))
        $fields += $field
    }
    $confirm = New-Object Windows.Forms.Button
    $confirm.Text = '保存'
    $confirm.Location = [Drawing.Point]::new(208, 144)
    $confirm.DialogResult = 'OK'
    $cancel = New-Object Windows.Forms.Button
    $cancel.Text = '取消'
    $cancel.Location = [Drawing.Point]::new(289, 144)
    $cancel.DialogResult = 'Cancel'
    $form.Controls.AddRange(@($confirm, $cancel))
    $form.AcceptButton = $confirm
    $form.CancelButton = $cancel
    $form.ActiveControl = $fields[0]
    try {
        if ($form.ShowDialog() -ne 'OK' -or $fields[0].TextLength -eq 0) {
            throw '需要密钥库口令才能签名。'
        }
        $store = $fields[0].Text
        $key = if ($fields[1].TextLength) { $fields[1].Text } else { $store }
        return [pscustomobject]@{ Keystore = $Keystore; Alias = $KeyAlias; Store = $store; Key = $key }
    } finally {
        foreach ($field in $fields) { $field.Clear() }
        $form.Dispose()
    }
}

function Protect-Text([string]$Value) {
    $plain = [Text.Encoding]::UTF8.GetBytes($Value)
    try {
        return [Convert]::ToBase64String(
            [Security.Cryptography.ProtectedData]::Protect(
                $plain, [Text.Encoding]::UTF8.GetBytes('FAwoo release signing'), [Security.Cryptography.DataProtectionScope]::CurrentUser
            )
        )
    } finally {
        [Array]::Clear($plain, 0, $plain.Length)
    }
}

function Unprotect-Text([string]$Value) {
    $encrypted = [Convert]::FromBase64String($Value)
    $plain = [Security.Cryptography.ProtectedData]::Unprotect(
        $encrypted, [Text.Encoding]::UTF8.GetBytes('FAwoo release signing'), [Security.Cryptography.DataProtectionScope]::CurrentUser
    )
    try { return [Text.Encoding]::UTF8.GetString($plain) }
    finally { [Array]::Clear($plain, 0, $plain.Length) }
}

function Save-SigningCredential($Credential) {
    [void](New-Item -ItemType Directory -Path $credentialDirectory -Force)
    $user = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $directory = [IO.DirectoryInfo]::new($credentialDirectory)
    $acl = $directory.GetAccessControl()
    $acl.SetAccessRuleProtection($true, $false)
    $rule = [Security.AccessControl.FileSystemAccessRule]::new(
        $user, 'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow'
    )
    $acl.SetAccessRule($rule)
    $directory.SetAccessControl($acl)
    $temporary = Join-Path $credentialDirectory "$([Guid]::NewGuid()).dpapi"
    try {
        $encryptedLines = @(
            (Protect-Text $Credential.Store),
            (Protect-Text $Credential.Key),
            (Protect-Text $Credential.Keystore),
            (Protect-Text $Credential.Alias)
        )
        [IO.File]::WriteAllLines($temporary, $encryptedLines, [Text.Encoding]::ASCII)
        Move-Item -LiteralPath $temporary -Destination $credentialPath -Force
    } finally {
        if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary -Force }
    }
}

function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "执行失败（退出码 $LASTEXITCODE）：$Program" }
}

$signer = Get-ChildItem (Join-Path $Sdk 'build-tools') -Directory |
    Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' } |
    Sort-Object { [version]$_.Name } -Descending |
    ForEach-Object { Join-Path $_.FullName 'lib\apksigner.jar' } |
    Where-Object { Test-Path -LiteralPath $_ } |
    Select-Object -First 1
if (!$signer) { throw 'Android SDK 缺少 apksigner。' }
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java.exe' }
$adb = Join-Path $Sdk 'platform-tools\adb.exe'
$Keystore = (Get-Item -LiteralPath $Keystore).FullName

if (!$SkipBuild -and !$CacheOnly) {
    Push-Location $project
    try { Invoke-Checked '.\gradlew.bat' @(':app:assembleRelease') } finally { Pop-Location }
}

$releaseDirectory = Join-Path $project 'app\build\outputs\apk\release'
$metadata = Get-Content -LiteralPath (Join-Path $releaseDirectory 'output-metadata.json') -Raw | ConvertFrom-Json
$name = $metadata.elements[0].outputFile
$unsigned = Join-Path $releaseDirectory $name
if (!(Test-Path -LiteralPath $unsigned)) { throw '请先构建 Release APK。' }
$credential = $null
if (!$RefreshCredential -and (Test-Path -LiteralPath $credentialPath)) {
    $encryptedLines = [IO.File]::ReadAllLines($credentialPath)
    if ($encryptedLines.Length -ne 4) { throw '签名凭据文件格式无效。' }
    $credential = [pscustomobject]@{
        Store = Unprotect-Text $encryptedLines[0]
        Key = Unprotect-Text $encryptedLines[1]
        Keystore = Unprotect-Text $encryptedLines[2]
        Alias = Unprotect-Text $encryptedLines[3]
    }
}
$newCredential = !$credential -or $credential.Keystore -ne $Keystore -or $credential.Alias -ne $KeyAlias
if ($newCredential) { $credential = Read-SigningCredential }

$temporaryApk = Join-Path ([IO.Path]::GetTempPath()) "fawoo-$([Guid]::NewGuid()).apk"
try {
    try {
        $env:FAWOO_SIGNING_STORE = [Net.NetworkCredential]::new('', $credential.Store).Password
        $env:FAWOO_SIGNING_KEY = [Net.NetworkCredential]::new('', $credential.Key).Password
        Invoke-Checked $java @(
            '-jar', $signer, 'sign', '--ks', $Keystore, '--ks-key-alias', $KeyAlias,
            '--ks-pass', 'env:FAWOO_SIGNING_STORE', '--key-pass', 'env:FAWOO_SIGNING_KEY',
            '--v4-signing-enabled', 'false', '--out', $temporaryApk, $unsigned
        )
    } finally {
        Remove-Item Env:FAWOO_SIGNING_STORE, Env:FAWOO_SIGNING_KEY -ErrorAction SilentlyContinue
    }
    Invoke-Checked $java @('-jar', $signer, 'verify', '--print-certs', $temporaryApk)
    if ($newCredential) {
        Save-SigningCredential $credential
        Write-Output '签名凭据已加密保存。'
    }
    if ($CacheOnly) { return }

    $output = Join-Path $project 'artifacts\signed'
    [void](New-Item -ItemType Directory -Path $output -Force)
    $signed = Join-Path $output $name
    Copy-Item -LiteralPath $temporaryApk -Destination $signed -Force
    $device = @()
    if ($DeviceSerial) { $device = @('-s', $DeviceSerial) }
    Invoke-Checked $adb ($device + @('install', '-r', $signed))
    Invoke-Checked $adb ($device + @('shell', 'am', 'start', '-W', '-n', 'com.nickwoluff.fawoo/.MainActivity'))
    Get-FileHash -LiteralPath $signed -Algorithm SHA256
} finally {
    if (Test-Path -LiteralPath $temporaryApk) { Remove-Item -LiteralPath $temporaryApk -Force }
}
