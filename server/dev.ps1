$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$jdkHome = $env:JAVA_HOME
if (-not $jdkHome -or -not (Test-Path -LiteralPath (Join-Path $jdkHome 'bin\javac.exe'))) {
    $jdkHome = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User')
}
if (-not $jdkHome -or -not (Test-Path -LiteralPath (Join-Path $jdkHome 'bin\javac.exe'))) {
    throw 'JDK 17+ not found. Install a JDK and set JAVA_HOME.'
}

$javac = Join-Path $jdkHome 'bin\javac.exe'
$java = Join-Path $jdkHome 'bin\java.exe'
$driver = Join-Path $PSScriptRoot 'lib\postgresql-42.7.14.jar'
$jsonDriver = Join-Path $PSScriptRoot 'lib\gson-2.15.0.jar'
$output = Join-Path $PSScriptRoot 'out'
if (-not (Test-Path -LiteralPath $driver)) {
    throw "PostgreSQL JDBC driver not found: $driver"
}
if (-not (Test-Path -LiteralPath $jsonDriver)) {
    throw "JSON library not found: $jsonDriver"
}

$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Recurse -File -Filter '*.java' |
    Select-Object -ExpandProperty FullName)
if ($sources.Count -eq 0) {
    throw 'No Java source files found.'
}
New-Item -ItemType Directory -Path $output -Force | Out-Null
Write-Host 'Compiling Java sources...'
& $javac -encoding UTF-8 -cp "$driver;$jsonDriver" -d $output $sources
if ($LASTEXITCODE -ne 0) {
    throw 'Java compilation failed.'
}

$promptedForPassword = $false
if (-not $env:DB_PASSWORD) {
    $secret = Read-Host 'PostgreSQL password' -AsSecureString
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
    try {
        $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
    $promptedForPassword = $true
}

try {
    Write-Host 'Starting clothing rental API...'
    & $java -cp "$output;$driver;$jsonDriver" app.http.ApiServer
    if ($LASTEXITCODE -ne 0) {
        throw 'API server stopped with an error.'
    }
} finally {
    if ($promptedForPassword) {
        Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue
    }
}
