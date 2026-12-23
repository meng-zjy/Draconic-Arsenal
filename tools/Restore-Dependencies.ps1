$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$libraryDirectory = Join-Path $projectRoot 'libs'
New-Item -ItemType Directory -Force -Path $libraryDirectory | Out-Null
$dependencies = Get-Content -LiteralPath (Join-Path $projectRoot 'dependencies.lock.json') -Raw | ConvertFrom-Json

foreach ($dependency in $dependencies) {
    $destination = Join-Path $libraryDirectory $dependency.file
    if (Test-Path -LiteralPath $destination) {
        $existingHash = (Get-FileHash -LiteralPath $destination -Algorithm SHA512).Hash
        if ($existingHash -ieq $dependency.sha512) {
            Write-Host "Verified $($dependency.file)"
            continue
        }
    }

    Write-Host "Downloading $($dependency.file)"
    Invoke-WebRequest -Uri $dependency.url -OutFile $destination -UseBasicParsing
    $downloadHash = (Get-FileHash -LiteralPath $destination -Algorithm SHA512).Hash
    if ($downloadHash -ine $dependency.sha512) {
        throw "SHA512 verification failed: $($dependency.file)"
    }
}
