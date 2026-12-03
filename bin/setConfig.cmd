SET WORKPATH=D:\wheelly-data
SET MODEL=.\model
SET REPORT=.\report
SET KPIS=%WORKPATH%\kpis
SET TEMP=%WORKPATH%\tmp
set CSVS=%WORKPATH%\csv
SET INFERENCE=%WORKPATH%\inference\inference.pb
rem Set to half number of phisical cores
SET OMP_NUM_THREADS=3
SET JAVA_FLAGS=--enable-native-access=ALL-UNNAMED -Xms2G -Xmx4G -Dorg.bytedeco.javacpp.maxbytes=8G -Dorg.bytedeco.javacpp.maxphysicalbytes=12G
