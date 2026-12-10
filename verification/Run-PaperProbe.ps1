param(
    [Parameter(Mandatory)][string]$ServerDirectory,
    [Parameter(Mandatory)][string]$HostJar,
    [Parameter(Mandatory)][string]$HostMain,
    [string]$Java = "java"
)
$ErrorActionPreference = "Stop"
$server = (Resolve-Path $ServerDirectory).Path
$hostFile = (Resolve-Path $HostJar).Path
if (!(Test-Path "$server/server.jar") -or !(Test-Path "$server/eula.txt")) {
    throw "Prepare an isolated directory with server.jar and an accepted eula.txt."
}
$probe = (Resolve-Path "$PSScriptRoot/consumer/build/fixture").Path
$work = New-Item -ItemType Directory "$server/probe-$([guid]::NewGuid())"
$agent = New-Item -ItemType Directory "$work/agent"
javac --release 21 -d $agent "$PSScriptRoot/agent/FixtureAgent.java"
if ($LASTEXITCODE) { throw "FixtureAgent compilation failed" }
Set-Content "$agent/MANIFEST.MF" "Premain-Class: FixtureAgent" -Encoding ascii
jar cfm "$work/agent.jar" "$agent/MANIFEST.MF" -C $agent FixtureAgent.class
if ($LASTEXITCODE) { throw "Agent packaging failed" }
$merged = New-Item -ItemType Directory "$work/merged"
Push-Location $merged
try {
    foreach ($library in Get-ChildItem "$probe/libraries/*.jar") {
        jar xf $library.FullName
        if ($LASTEXITCODE) { throw "Invalid library: $library" }
    }
    jar xf $hostFile
    if ($LASTEXITCODE) { throw "Invalid host: $hostFile" }
    Copy-Item -Recurse "$probe/verification" .
    New-Item -Force -ItemType Directory "$server/plugins" | Out-Null
    jar cf "$server/plugins/ItemelVerificationHost.jar" .
    if ($LASTEXITCODE) { throw "Host assembly failed" }
} finally { Pop-Location }
Push-Location $server
try {
    $process = Start-Process $Java -ArgumentList @('-Xmx1G', "`"-javaagent:$work/agent.jar=$HostMain`"", '-jar', 'server.jar', '--nogui', '--nojline', '--noconsole') -WorkingDirectory $server -WindowStyle Hidden -PassThru -RedirectStandardOutput "$work/server.log" -RedirectStandardError "$work/error.log"
    if (!$process.WaitForExit(180000)) {
        $process.Kill()
        throw "Verification server timed out. See $work/server.log"
    }
    if ($process.ExitCode -or !(Select-String -Path "$work/server.log" -SimpleMatch -Pattern "ITEMEL FIXTURE PASS" -Quiet)) {
        throw "Paper verification failed. See $work/server.log"
    }
    Write-Output "Paper verification passed. See $work/server.log"
} finally { Pop-Location }
