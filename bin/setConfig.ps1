$env:WORKPATH = "D:\wheelly-data"
$env:MODEL = ".\model"
$env:REPORT = ".\report"
$env:KPIS = "$env:WORKPATH\kpis"
$env:TEMP = "$env:WORKPATH\tmp"
$env:CSVS = "$env:WORKPATH\csv"
$env:INFERENCE = "$env:WORKPATH\inference\inference.pb"
#$env:BACKEND_PRIORITY_CPU="200"
$env:BACKEND_PRIORITY_CPU="1"

# Set to half the number of physical cores
$env:OMP_NUM_THREADS = "4"

# Array used to safely pass each flag to java.exe (avoids dot-parsing issues with -D... properties)
$JavaFlags = @(
    "--enable-native-access=ALL-UNNAMED",
    "-Xms2G",
    "-Xmx4G",
    "-Dorg.bytedeco.javacpp.maxbytes=8G",
    "-Dorg.bytedeco.javacpp.maxphysicalbytes=0"
)
