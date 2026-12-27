# Builds the signed app bundle for the Play Store. Makes the signing key the first time.
$ErrorActionPreference = 'Stop'
$key = Join-Path $env:USERPROFILE 'reel-blocker-key.jks'
$bundle = Join-Path $PSScriptRoot 'app\build\outputs\bundle\release\app-release.aab'

if (-not $env:JAVA_HOME) {
    $env:JAVA_HOME = (Get-ChildItem "$env:ProgramFiles\Eclipse Adoptium" -Directory -Filter 'jdk-*' | Select-Object -Last 1).FullName
}
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }

function Read-Password($prompt) { [Net.NetworkCredential]::new('', (Read-Host $prompt -AsSecureString)).Password }

try {
    if (Test-Path $key) {
        $env:REEL_KEY_PASSWORD = Read-Password 'Password for your signing key'
    } else {
        $env:REEL_KEY_PASSWORD = Read-Password 'Choose a password for your new signing key (12 or more characters)'
        if ($env:REEL_KEY_PASSWORD.Length -lt 12) { throw 'Use at least 12 characters.' }
        if ((Read-Password 'Type it once more') -cne $env:REEL_KEY_PASSWORD) { throw 'Those were not the same.' }
        & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore $key -alias upload -keyalg RSA -keysize 4096 `
            -validity 10000 -dname 'CN=Reel Blocker' -storepass:env REEL_KEY_PASSWORD
        if ($LASTEXITCODE) { throw 'The key could not be made.' }
        Write-Host "Your key is $key. Back it up, and keep the password in your password manager."
    }
    $env:REEL_KEY_FILE = $key
    if (Test-Path $bundle) { Remove-Item $bundle }
    # The configuration cache would keep a copy of the password on disk.
    & "$PSScriptRoot\gradlew.bat" -p $PSScriptRoot testDebugUnitTest bundleRelease --no-configuration-cache --console=plain
    if ($LASTEXITCODE) { throw 'The build failed. A wrong password is the most likely reason.' }
    Write-Host "Ready to upload: $bundle"
} finally {
    Remove-Item Env:REEL_KEY_PASSWORD, Env:REEL_KEY_FILE -ErrorAction SilentlyContinue
}
