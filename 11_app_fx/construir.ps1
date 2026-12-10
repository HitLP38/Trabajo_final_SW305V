[CmdletBinding()]
param([switch]$Zip)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
if (-not $env:JAVA_HOME) { throw 'Defina JAVA_HOME hacia Liberica JDK 21 Full.' }
$bin = Join-Path $env:JAVA_HOME 'bin'
$java = Join-Path $bin 'java.exe'
if (-not (Test-Path -LiteralPath $java)) { throw 'JAVA_HOME no apunta a un JDK.' }
if (-not ((& $java --list-modules) -match '^javafx.controls')) { throw 'Este JDK no contiene JavaFX.' }
# Solo se limpian destinos generados dentro de 11_app_fx.
function Limpiar-Generado([string]$rel) {
    $path = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot $rel))
    if (-not $path.StartsWith($PSScriptRoot + '\',[StringComparison]::OrdinalIgnoreCase)) { throw "Ruta fuera de 11_app_fx: $path" }
    if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Recurse -Force }
}
foreach ($p in 'out','build/jar','dist/RedLuz') { Limpiar-Generado $p }
$null = New-Item -ItemType Directory -Force 'out','build/jar','dist'
$archivos = @(Get-ChildItem -LiteralPath '../06_codigo/src' -Filter '*.java' -Recurse | Where-Object Name -ne 'Main.java')
$archivos += @(Get-ChildItem -LiteralPath 'src' -Filter '*.java' -Recurse)
$utf8 = New-Object Text.UTF8Encoding($false)
[IO.File]::WriteAllLines((Join-Path $PSScriptRoot 'build/fuentes.txt'),[string[]]@($archivos | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' }),$utf8)
& (Join-Path $bin 'javac.exe') -encoding UTF-8 -d out '@build/fuentes.txt'
if ($LASTEXITCODE) { throw 'javac falló.' }
Copy-Item -LiteralPath 'src/redluz/app/recursos' -Destination 'out/redluz/app' -Recurse
& (Join-Path $bin 'jar.exe') --create --file build/jar/RedLuz.jar --main-class redluz.app.Lanzador -C out .
if ($LASTEXITCODE) { throw 'jar falló.' }
Copy-Item -LiteralPath 'build/jar/RedLuz.jar' -Destination 'dist/RedLuz.jar' -Force
& (Join-Path $bin 'jpackage.exe') --type app-image --name RedLuz --input build/jar --main-jar RedLuz.jar --main-class redluz.app.Lanzador --icon icono/RedLuz.ico --dest dist --add-modules 'java.base,java.desktop,javafx.controls,javafx.graphics,javafx.base'
if ($LASTEXITCODE) { throw 'jpackage falló.' }
if ($Zip) { Compress-Archive -LiteralPath 'dist/RedLuz' -DestinationPath 'dist/RedLuz-v3-windows.zip' -Force }
Write-Output 'Ejecutable listo: dist/RedLuz/RedLuz.exe'
