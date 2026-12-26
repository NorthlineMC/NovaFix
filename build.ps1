[CmdletBinding()]
param(
    [string] $PaperHome = $env:PAPER_HOME
)

$ErrorActionPreference = 'Stop'
if (-not $PaperHome) {
    throw 'Specify -PaperHome or set PAPER_HOME to your Paper server directory.'
}
$libs = Join-Path (Resolve-Path -LiteralPath $PaperHome).Path 'libraries'
$patterns = @(
    'io/papermc/paper/paper-api/*/*277-stable.jar'
    'net/kyori/*/5.2.0/*.jar'
    'net/kyori/examination*/*/*.jar'
    'net/md-5/bungeecord-chat/*/*.jar'
    'org/jetbrains/annotations/26*/*.jar'
    'com/google/guava/guava/33.6*/*.jar'
    'org/slf4j/slf4j-api/*18/*.jar'
)
$dependencies = foreach ($pattern in $patterns) {
    Get-Item -Path (Join-Path $libs $pattern) -ErrorAction SilentlyContinue
}
if (-not ($dependencies.Name -contains 'paper-api-26.3.build.277-stable.jar')) {
    throw 'Paper API build 26.3-277 not found. Check your Paper libraries directory.'
}
$dependencies += Get-Item -Path (Join-Path $PaperHome 'plugins/Nova-0.25.0-alpha.11*.jar'),(Join-Path $PaperHome 'plugins/ViaVersion-*.jar')
$classpath = $dependencies.FullName -join [IO.Path]::PathSeparator
$build = Join-Path $PSScriptRoot 'build'
$classes = Join-Path $build 'classes'
$artifact = Join-Path $build 'NovaFix.jar'
$source = (Get-ChildItem -Path (Join-Path $PSScriptRoot 'src/main/java/local/novafix/*.java')).FullName
$resources = Join-Path $PSScriptRoot 'src/main/resources'
New-Item -ItemType Directory -Force -Path $classes | Out-Null

& javac --release 25 -encoding UTF-8 -proc:none -cp $classpath -d $classes $source
if ($LASTEXITCODE) { throw 'Compilation failed.' }

& jar cf $artifact -C $classes local/novafix -C $resources plugin.yml -C $PSScriptRoot LICENSE
if ($LASTEXITCODE) { throw 'Packaging failed.' }
Write-Output $artifact
