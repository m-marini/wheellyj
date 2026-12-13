# PowerShell script to run on Windows

# Uncomment the following two lines if you'd like to use a specific JDK
# $env:JAVA_HOME = "C:\Path\To\Your\JDK"
# $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

# Set-Location ..
Write-Host ""
# Start-Process javaw -ArgumentList '-jar', 'lib/wheelly-0.22.0.jar'
# java -jar "lib/wheelly-0.22.0.jar" $args[0] $args[1]

# Verifica che java e javaw siano disponibili nel PATH
$javaCmd = Get-Command java -ErrorAction SilentlyContinue
$javawCmd = Get-Command javaw -ErrorAction SilentlyContinue

if (-not $javaCmd -or -not $javawCmd) {
    Write-Host ""
    Write-Host "Failed to run java." -ForegroundColor Red
    Write-Host "Java runtime environment is required to run the application."
    Write-Host "Setup Java environment at first."
    Write-Host ""
    Write-Host "The java command should be in PATH system environment variable."
    Write-Host ""
    Write-Host "If you would like to run java in your specified folder, you can edit runnit.ps1"
    Write-Host "setting your JAVA_HOME as followings."
    Write-Host "    before:"
    Write-Host '      # $env:JAVA_HOME = "..."'
    Write-Host '      # $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"'
    Write-Host "    after:"
    Write-Host '      $env:JAVA_HOME = "..."'
    Write-Host '      $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"'
    Write-Host ""
    Read-Host "Press ENTER to Continue..."
    exit 1
}

# Initialise the JavaFlags environment variable if it is not already set or is empty
if ([string]::IsNullOrWhiteSpace($env:JavaFlags)) {
    $env:JavaFlags = "--enable-native-access=ALL-UNNAMED -Xms2G -Xmx4G -Dorg.bytedeco.javacpp.maxbytes=8G -Dorg.bytedeco.javacpp.maxphysicalbytes=10G"
}

# Split the environment variable string into an array of separate arguments for java.exe
$parsedJavaFlags = $env:JavaFlags -split '\s+'

# Run the application forwarding all script arguments
& java @parsedJavaFlags -cp "lib/*;../classes" @args
