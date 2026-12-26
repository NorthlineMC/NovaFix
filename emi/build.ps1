param([string]$PaperHome=$env:PAPER_HOME, [string]$MinecraftHome=$env:MINECRAFT_HOME)
$ErrorActionPreference='Stop'
if (!$PaperHome -or !$MinecraftHome) { throw 'Specify -PaperHome and -MinecraftHome or set PAPER_HOME and MINECRAFT_HOME.' }
$PaperHome=(Resolve-Path -LiteralPath $PaperHome).Path
$MinecraftHome=(Resolve-Path -LiteralPath $MinecraftHome).Path
Set-Location "$PSScriptRoot/.."
New-Item -ItemType Directory -Force build | Out-Null
if(!(Test-Path build/emi.jar)){
  $file=(Invoke-RestMethod https://api.modrinth.com/v2/version/GMv7pih4).files[0]
  Invoke-WebRequest $file.url -OutFile build/emi.jar
}
if((Get-FileHash build/emi.jar).Hash -ne '9063D11443B11AC63A06640729B49090EE291973FD42F9499636827264BA99A2'){throw 'Unexpected EMI dependency'}
New-Item -ItemType Directory -Force build/emi-classes | Out-Null
$cp="build/emi.jar;$MinecraftHome/versions/26.3/26.3.jar;"+((Get-Item "$PaperHome/libraries/com/google/code/gson/gson/*/*.jar","$PaperHome/libraries/com/mojang/*/*/*.jar","$PaperHome/libraries/com/google/guava/guava/33.6*/*.jar").FullName -join ';')
python emi/catalog.py $PaperHome
if($LASTEXITCODE){throw 'catalog'}
javac -encoding UTF-8 -proc:none -cp $cp -d build/emi-classes emi/src/*.java
if($LASTEXITCODE){throw 'Java failed'}
jar cf build/NovaFix-EMI-26.3.jar -C build/emi-classes . -C emi/resources .
if($LASTEXITCODE){throw 'jar failed'}
