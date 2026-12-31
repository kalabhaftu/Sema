param(
    [string]$Version = "",
    [switch]$CreateTag,
    [switch]$PushTag
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot

try {
    if (-not $env:JAVA_HOME -or -not (Test-Path $env:JAVA_HOME)) {
        $jdk17 = Get-ChildItem "C:\Program Files\Microsoft\jdk-17*" -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($jdk17) {
            $env:JAVA_HOME = $jdk17.FullName
        }
    }

    Write-Host "==> Running unit tests..." -ForegroundColor Cyan
    & .\gradlew.bat testDebugUnitTest --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Unit tests failed." }

    Write-Host "==> Building R8-shrunk release APK..." -ForegroundColor Cyan
    & .\gradlew.bat assembleRelease --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Release build failed." }

    $releaseDir = Join-Path $repoRoot "app\build\outputs\apk\release"
    $signedApk = Join-Path $releaseDir "app-release.apk"
    $unsignedApk = Join-Path $releaseDir "app-release-unsigned.apk"
    $mappingFile = Join-Path $repoRoot "app\build\outputs\mapping\release\mapping.txt"

    if (Test-Path $signedApk) {
        $apk = Get-Item $signedApk
        $label = "SIGNED"
    } elseif (Test-Path $unsignedApk) {
        $apk = Get-Item $unsignedApk
        $label = "UNSIGNED (set SEMA_KEYSTORE_PATH/PASSWORD/ALIAS/KEY_PASSWORD to sign)"
    } else {
        throw "No release APK found in $releaseDir"
    }

    $sizeMb = [math]::Round($apk.Length / 1MB, 2)
    Write-Host "==> Built [$label]: $($apk.FullName) ($sizeMb MB)" -ForegroundColor Green
    if (Test-Path $mappingFile) {
        Write-Host "==> R8 mapping file: $mappingFile" -ForegroundColor Green
    }

    if ($CreateTag) {
        if ([string]::IsNullOrWhiteSpace($Version)) {
            throw "Pass -Version vX.Y.Z when using -CreateTag."
        }
        if (-not $Version.StartsWith("v")) {
            $Version = "v$Version"
        }
        git tag -a $Version -m "Release $Version"
        Write-Host "==> Created git tag $Version" -ForegroundColor Green
        if ($PushTag) {
            git push origin $Version
            Write-Host "==> Pushed tag $Version to trigger GitHub Release workflow" -ForegroundColor Green
        }
    }
} finally {
    Pop-Location
}
