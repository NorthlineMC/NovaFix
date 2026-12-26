param([string]$MinecraftHome=$env:MINECRAFT_HOME)
$ErrorActionPreference='Stop'
if (!$MinecraftHome) { throw 'Specify -MinecraftHome or set MINECRAFT_HOME.' }
$mc=(Resolve-Path -LiteralPath $MinecraftHome).Path
Set-Location "$PSScriptRoot/../build"

$libs=(Get-Content "$mc/versions/26.3/26.3.json" -Raw | ConvertFrom-Json).libraries | ForEach-Object { $path="$mc/libraries/"+$_.downloads.artifact.path;if(Test-Path $path){$path}}
$cp=".;NovaFix-EMI-26.3.jar;emi.jar;$mc/versions/26.3/26.3.jar;$mc/libraries/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar;"+($libs -join ';')
javac -cp $cp -proc:none -d . ../emi/Check.java
if($LASTEXITCODE){throw 'compile'}
java -cp $cp local.novafix.emi.Check
if($LASTEXITCODE){throw 'test'}
