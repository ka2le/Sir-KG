$ErrorActionPreference = 'Stop'
$scope = 'E:/Codex/Training App/verification/web-parity'
$sdk = 'C:/Users/kallek/AppData/Local/Android/Sdk'
$lease = $null
$emulator = $null
try {
    try { $lease = [IO.File]::Open('E:/Codex/App UI Reference/.emulator-capture.lock', 'OpenOrCreate', 'ReadWrite', 'None') }
    catch [IO.IOException] { Write-Output "CAPTURE_LEASE_BUSY: $($_.Exception.Message)"; exit 75 }
    if (Test-Path "$scope/stop-capture.signal") { Remove-Item -LiteralPath "$scope/stop-capture.signal" }
    New-Item -ItemType Directory -Force "$scope/android-home/avd/SirKgWebParity.avd" | Out-Null
    $env:ANDROID_USER_HOME = "$scope/android-home"
    $env:ANDROID_EMULATOR_HOME = "$scope/android-home"
    $env:ANDROID_AVD_HOME = "$scope/android-home/avd"
    $env:ANDROID_HOME = $sdk
    @"
avd.ini.encoding=UTF-8
path=$scope/android-home/avd/SirKgWebParity.avd
target=android-36
"@ | Set-Content "$scope/android-home/avd/SirKgWebParity.ini"
    @"
AvdId=SirKgWebParity
avd.ini.displayname=Sir KG Web Parity (task owned)
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=2048
hw.lcd.width=1080
hw.lcd.height=2400
hw.lcd.density=420
hw.keyboard=yes
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader_indirect
hw.audioInput=no
hw.audioOutput=no
hw.sdCard=no
disk.dataPartition.size=2G
image.sysdir.1=$sdk/system-images/android-36/google_apis/x86_64/
tag.id=google_apis
tag.display=Google APIs
PlayStore.enabled=false
"@ | Set-Content "$scope/android-home/avd/SirKgWebParity.avd/config.ini"
    $emulator = Start-Process "$sdk/emulator/emulator.exe" -ArgumentList @('-avd','SirKgWebParity','-port','5632','-no-window','-no-snapshot','-no-boot-anim','-no-audio','-gpu','swiftshader_indirect','-memory','2048') -WindowStyle Hidden -PassThru -RedirectStandardOutput "$scope/emulator.out.log" -RedirectStandardError "$scope/emulator.err.log"
    Write-Output "CAPTURE_LEASE_ACQUIRED emulator=$($emulator.Id) serial=emulator-5632"
    Start-Sleep -Seconds 2
    if ($emulator.HasExited) { throw 'Owned emulator exited during startup; see emulator.err.log.' }
    $watcher = [IO.FileSystemWatcher]::new($scope, 'stop-capture.signal')
    $watcher.EnableRaisingEvents = $true
    if (!(Test-Path "$scope/stop-capture.signal")) { $null = $watcher.WaitForChanged([IO.WatcherChangeTypes]::Created, 3600000) }
    $watcher.Dispose()
} finally {
    if ($emulator -and !$emulator.HasExited) { & "$sdk/platform-tools/adb.exe" -s emulator-5632 emu kill; $emulator.WaitForExit(15000) | Out-Null; if (!$emulator.HasExited) { Stop-Process -Id $emulator.Id } }
    if ($lease) { $lease.Dispose(); Write-Output 'CAPTURE_LEASE_RELEASED' }
}
